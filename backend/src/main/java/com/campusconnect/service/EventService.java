package com.campusconnect.service;

import com.campusconnect.dto.common.PageResponse;
import com.campusconnect.dto.event.EventOrder;
import com.campusconnect.dto.event.EventRequest;
import com.campusconnect.dto.event.EventResponse;
import com.campusconnect.entity.Club;
import com.campusconnect.entity.Event;
import com.campusconnect.entity.EventCategory;
import com.campusconnect.entity.EventStatus;
import com.campusconnect.entity.Role;
import com.campusconnect.exception.BadRequestException;
import com.campusconnect.exception.ResourceNotFoundException;
import com.campusconnect.repository.ClubRepository;
import com.campusconnect.repository.EventRepository;
import com.campusconnect.repository.RegistrationRepository;
import com.campusconnect.security.CustomUserDetails;
import com.campusconnect.specification.EventSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventService {

    private final EventRepository eventRepository;
    private final ClubRepository clubRepository;
    private final RegistrationRepository registrationRepository;
    private final FileStorageService fileStorageService;
    private final EventMapper eventMapper;

    public PageResponse<EventResponse> listApprovedEvents(EventCategory category, String search, EventOrder order,
                                                          Pageable pageable) {
        Specification<Event> spec = EventSpecifications.hasStatus(EventStatus.APPROVED);
        if (category != null) {
            spec = spec.and(EventSpecifications.hasCategory(category));
        }
        if (search != null && !search.isBlank()) {
            spec = spec.and(EventSpecifications.matchesKeyword(search));
        }
        // Any client-supplied ?sort= is ignored: only the whitelisted orders are allowed.
        Pageable sortedPageable = org.springframework.data.domain.PageRequest.of(
                pageable.getPageNumber(), pageable.getPageSize(), order.toSort());
        Page<Event> events = eventRepository.findAll(spec, sortedPageable);
        return PageResponse.from(events, eventMapper.toResponses(events.getContent()));
    }

    public List<EventResponse> listMyEvents(Long organizerId) {
        return eventMapper.toResponses(eventRepository.findByOrganizerId(organizerId));
    }

    public List<EventResponse> listPendingEvents() {
        return eventMapper.toResponses(eventRepository.findByStatus(EventStatus.PENDING));
    }

    public PageResponse<EventResponse> listAllEvents(EventStatus status, Pageable pageable) {
        Page<Event> events = status != null
                ? eventRepository.findByStatus(status, pageable)
                : eventRepository.findAll(pageable);
        return PageResponse.from(events, eventMapper.toResponses(events.getContent()));
    }

    public EventResponse getEvent(Long eventId, CustomUserDetails principal) {
        Event event = findEventOrThrow(eventId);
        assertViewable(event, principal);

        Boolean isRegistered = null;
        if (principal != null && principal.getRole() == Role.STUDENT) {
            isRegistered = registrationRepository.existsByStudentIdAndEventId(principal.getId(), eventId);
        }
        return eventMapper.toResponse(event, isRegistered);
    }

    @Transactional
    public EventResponse createEvent(Long organizerId, EventRequest request) {
        validateTimes(request);
        validateNotInPast(request);

        Club club = clubRepository.findByOrganizerId(organizerId)
                .orElseThrow(() -> new IllegalStateException("Organizer has no associated club: " + organizerId));

        Event event = Event.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .eventDate(request.getEventDate())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .location(request.getLocation())
                .capacity(request.getCapacity())
                .category(request.getCategory())
                .status(EventStatus.PENDING)
                .organizer(club.getOrganizer())
                .club(club)
                .build();

        return eventMapper.toResponse(eventRepository.save(event));
    }

    @Transactional
    public EventResponse updateEvent(Long eventId, Long organizerId, EventRequest request) {
        validateTimes(request);

        // Same row lock RegistrationService.register takes, so a registration can't
        // land between the capacity check below and this update committing.
        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found: " + eventId));
        assertOwnedBy(event, organizerId);

        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new BadRequestException("Cannot edit a " + event.getStatus().name().toLowerCase() + " event");
        }

        // Only when rescheduling: an in-progress event must stay editable (e.g. to
        // fix a typo) even though its start time is now in the past.
        boolean rescheduled = !request.getEventDate().equals(event.getEventDate())
                || !request.getStartTime().equals(event.getStartTime());
        if (rescheduled) {
            validateNotInPast(request);
        }

        long registeredCount = registrationRepository.countByEventId(eventId);
        if (request.getCapacity() < registeredCount) {
            throw new BadRequestException(
                    "Capacity cannot be lower than the " + registeredCount + " students already registered");
        }

        // Admins moderate what an event *is* (title, description, category), not its
        // logistics. Re-approving an approved event for a room change would block new
        // sign-ups while it waits in the queue, so only content edits require it.
        boolean contentChanged = !request.getTitle().equals(event.getTitle())
                || !request.getDescription().equals(event.getDescription())
                || request.getCategory() != event.getCategory();

        event.setTitle(request.getTitle());
        event.setDescription(request.getDescription());
        event.setEventDate(request.getEventDate());
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());
        event.setLocation(request.getLocation());
        event.setCapacity(request.getCapacity());
        event.setCategory(request.getCategory());

        // Pending and rejected events always (re)enter the queue: editing a rejected
        // event is how an organizer resubmits it.
        if (event.getStatus() != EventStatus.APPROVED || contentChanged) {
            event.setStatus(EventStatus.PENDING);
            event.setRejectionReason(null);
        }

        return eventMapper.toResponse(event);
    }

    @Transactional
    public void deleteEvent(Long eventId, Long requesterId, boolean isAdmin) {
        Event event = findEventOrThrow(eventId);

        if (!isAdmin) {
            assertOwnedBy(event, requesterId);
            if (event.getStatus() != EventStatus.PENDING && event.getStatus() != EventStatus.REJECTED) {
                throw new BadRequestException(
                        "Only pending or rejected events can be deleted; contact an admin for an approved event");
            }
        }

        // registrations.event_id is a plain foreign key (no ON DELETE CASCADE), so
        // the event's registrations must go first or the delete fails on the FK.
        registrationRepository.deleteByEventId(eventId);
        eventRepository.delete(event);
    }

    @Transactional
    public EventResponse approveEvent(Long eventId) {
        Event event = findEventOrThrow(eventId);
        if (event.getStatus() != EventStatus.PENDING) {
            throw new BadRequestException("Only pending events can be approved");
        }
        if (event.hasStarted(LocalDateTime.now())) {
            throw new BadRequestException("Cannot approve an event that has already started");
        }
        event.setStatus(EventStatus.APPROVED);
        event.setRejectionReason(null);
        return eventMapper.toResponse(event);
    }

    @Transactional
    public EventResponse rejectEvent(Long eventId, String reason) {
        Event event = findEventOrThrow(eventId);
        if (event.getStatus() != EventStatus.PENDING) {
            throw new BadRequestException("Only pending events can be rejected");
        }
        event.setStatus(EventStatus.REJECTED);
        event.setRejectionReason(reason);
        return eventMapper.toResponse(event);
    }

    @Transactional
    public EventResponse cancelEvent(Long eventId, Long requesterId, boolean isAdmin) {
        Event event = findEventOrThrow(eventId);
        if (!isAdmin) {
            assertOwnedBy(event, requesterId);
        }
        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new BadRequestException("Event is already " + event.getStatus().name().toLowerCase());
        }
        event.setStatus(EventStatus.CANCELLED);
        return eventMapper.toResponse(event);
    }

    @Transactional
    public EventResponse updateEventBanner(Long eventId, Long organizerId, MultipartFile file) {
        Event event = findEventOrThrow(eventId);
        assertOwnedBy(event, organizerId);

        event.setBannerUrl(fileStorageService.storeImage(file, "events"));
        return eventMapper.toResponse(event);
    }

    Event findEventOrThrow(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found: " + eventId));
    }

    private void assertOwnedBy(Event event, Long organizerId) {
        if (!event.getOrganizer().getId().equals(organizerId)) {
            throw new AccessDeniedException("You can only manage your own events");
        }
    }

    private void assertViewable(Event event, CustomUserDetails principal) {
        if (event.getStatus() == EventStatus.APPROVED || event.getStatus() == EventStatus.COMPLETED) {
            return;
        }
        boolean isOwner = principal != null && principal.getId().equals(event.getOrganizer().getId());
        boolean isAdmin = principal != null && principal.getRole() == Role.ADMIN;
        // A student who signed up keeps access while the event is back in review or
        // has been cancelled, instead of their "My Events" link turning into a 404.
        boolean isRegisteredStudent = principal != null && principal.getRole() == Role.STUDENT
                && registrationRepository.existsByStudentIdAndEventId(principal.getId(), event.getId());
        if (!isOwner && !isAdmin && !isRegisteredStudent) {
            // Hide existence of non-approved events from everyone else.
            throw new ResourceNotFoundException("Event not found: " + event.getId());
        }
    }

    private void validateTimes(EventRequest request) {
        if (!request.getStartTime().isBefore(request.getEndTime())) {
            throw new BadRequestException("Start time must be before end time");
        }
    }

    /** @FutureOrPresent on the DTO only checks the date, so "today at an earlier hour" got through. */
    private void validateNotInPast(EventRequest request) {
        if (!LocalDateTime.of(request.getEventDate(), request.getStartTime()).isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Event start time must be in the future");
        }
    }
}
