package mg.lagrace.api.booking.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import mg.lagrace.api.booking.charge.BookingCharge;
import mg.lagrace.api.booking.charge.persistence.BookingChargeRepository;
import mg.lagrace.api.booking.core.Booking;
import mg.lagrace.api.booking.core.BookingLineStatus;
import mg.lagrace.api.booking.core.BookingLineStatusRepository;
import mg.lagrace.api.booking.core.BookingOrigin;
import mg.lagrace.api.booking.core.BookingRepository;
import mg.lagrace.api.booking.core.BookingStatus;
import mg.lagrace.api.booking.core.BookingStatusHistory;
import mg.lagrace.api.booking.core.BookingStatusHistoryRepository;
import mg.lagrace.api.booking.core.BookingStatusRepository;
import mg.lagrace.api.booking.dto.meeting.BookingMeetingRoomRequest;
import mg.lagrace.api.booking.dto.pool.BookingPoolRequest;
import mg.lagrace.api.booking.dto.room.BookingRoomRequest;
import mg.lagrace.api.booking.dto.space.BookingSpaceRequest;
import mg.lagrace.api.booking.meetingroom.BookingMeetingRoom;
import mg.lagrace.api.booking.meetingroom.persistence.BookingMeetingRoomRepository;
import mg.lagrace.api.booking.pool.BookingPool;
import mg.lagrace.api.booking.pool.persistence.BookingPoolRepository;
import mg.lagrace.api.booking.room.BookingRoom;
import mg.lagrace.api.booking.room.persistence.BookingRoomRepository;
import mg.lagrace.api.booking.space.BookingSpace;
import mg.lagrace.api.booking.space.persistence.BookingSpaceRepository;
import mg.lagrace.api.catalog.additionalservice.AdditionalService;
import mg.lagrace.api.catalog.additionalservice.CateringCondition;
import mg.lagrace.api.catalog.additionalservice.persistence.AdditionalServiceRepository;
import mg.lagrace.api.catalog.meetingroom.MeetingRoom;
import mg.lagrace.api.catalog.pool.Pool;
import mg.lagrace.api.catalog.pool.PoolRate;
import mg.lagrace.api.catalog.pool.PoolService;
import mg.lagrace.api.catalog.pool.persistence.PoolRepository;
import mg.lagrace.api.catalog.pool.persistence.PoolServiceRepository;
import mg.lagrace.api.catalog.restaurant.MenuItem;
import mg.lagrace.api.catalog.restaurant.MenuItemRate;
import mg.lagrace.api.catalog.restaurant.persistence.MenuItemRateRepository;
import mg.lagrace.api.catalog.restaurant.persistence.MenuItemRepository;
import mg.lagrace.api.catalog.room.Room;
import mg.lagrace.api.catalog.space.BanquetRate;
import mg.lagrace.api.catalog.space.Space;
import mg.lagrace.api.catalog.space.SpaceEvent;
import mg.lagrace.api.catalog.space.SpaceRate;
import mg.lagrace.api.catalog.space.SpaceEventRepository;
import mg.lagrace.api.catalog.space.SpaceRepository;
import mg.lagrace.api.customer.Customer;
import mg.lagrace.api.customer.persistence.CustomerRepository;
import mg.lagrace.api.dashboard.BookingBalance;
import mg.lagrace.api.dashboard.persistence.BookingBalanceRepository;
import mg.lagrace.api.exceptions.ConflictException;
import mg.lagrace.api.exceptions.ResourceNotFoundException;
import mg.lagrace.api.exceptions.UnprocessableEntityException;
import mg.lagrace.api.exceptions.ValidationException;
import mg.lagrace.api.website.dto.WebsiteBookingRequest;
import mg.lagrace.api.website.dto.WebsiteBookingResponse;
import mg.lagrace.api.notification.application.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebsiteBookingService {
    private static final ZoneId HOTEL_ZONE = ZoneId.of("Indian/Antananarivo");

    private final CustomerRepository customers;
    private final BookingRepository bookings;
    private final BookingStatusRepository bookingStatuses;
    private final BookingLineStatusRepository lineStatuses;
    private final BookingStatusHistoryRepository statusHistory;
    private final BookingRoomRepository bookingRooms;
    private final BookingPoolRepository bookingPools;
    private final BookingSpaceRepository bookingSpaces;
    private final BookingMeetingRoomRepository bookingMeetingRooms;
    private final BookingChargeRepository charges;
    private final BookingBalanceRepository balances;
    private final BookingRoomService bookingRoomService;
    private final BookingPoolService poolBookingService;
    private final BookingSpaceService spaceBookingService;
    private final BookingMeetingRoomService meetingBookingService;
    private final PoolRepository poolRepository;
    private final PoolServiceRepository poolServices;
    private final SpaceRepository spaceRepository;
    private final SpaceEventRepository spaceEvents;
    private final AdditionalServiceRepository additionalServices;
    private final MenuItemRepository menuItems;
    private final MenuItemRateRepository menuItemRates;
    private final NotificationService notifications;
    public WebsiteBookingService(CustomerRepository customers, BookingRepository bookings,
            BookingStatusRepository bookingStatuses, BookingLineStatusRepository lineStatuses,
            BookingStatusHistoryRepository statusHistory, BookingRoomRepository bookingRooms,
            BookingPoolRepository bookingPools, BookingSpaceRepository bookingSpaces,
            BookingMeetingRoomRepository bookingMeetingRooms, BookingChargeRepository charges,
            BookingBalanceRepository balances, BookingRoomService bookingRoomService,
            BookingPoolService poolBookingService, BookingSpaceService spaceBookingService,
            BookingMeetingRoomService meetingBookingService,
            PoolRepository poolRepository,
            PoolServiceRepository poolServices,
            SpaceRepository spaceRepository,
            SpaceEventRepository spaceEvents, AdditionalServiceRepository additionalServices,
            MenuItemRepository menuItems, MenuItemRateRepository menuItemRates,
            NotificationService notifications) {
        this.customers = customers; this.bookings = bookings; this.bookingStatuses = bookingStatuses;
        this.lineStatuses = lineStatuses; this.statusHistory = statusHistory;
        this.bookingRooms = bookingRooms; this.bookingPools = bookingPools; this.bookingSpaces = bookingSpaces;
        this.bookingMeetingRooms = bookingMeetingRooms; this.charges = charges; this.balances = balances;
        this.bookingRoomService = bookingRoomService; this.poolBookingService = poolBookingService;
        this.spaceBookingService = spaceBookingService; this.meetingBookingService = meetingBookingService;
        this.poolRepository = poolRepository; this.poolServices = poolServices;
        this.spaceRepository = spaceRepository;
        this.spaceEvents = spaceEvents;
        this.additionalServices = additionalServices; this.menuItems = menuItems;
        this.menuItemRates = menuItemRates;
        this.notifications = notifications;
    }

    @Transactional
    public WebsiteBookingResponse create(WebsiteBookingRequest request) {
        if (request == null || !request.hasAtLeastOneService()) {
            throw new ValidationException("Sélectionnez au moins une prestation.");
        }
        Customer customer = new Customer();
        assignCustomerName(customer, request.name());
        customer.setEmail(clean(request.email()));
        customer.setPhone(clean(request.phone()));
        customer.setAddress(clean(request.address()));
        customer = customers.saveAndFlush(customer);

        if (request.rooms() != null && !request.rooms().isEmpty()) {
            BookingRoomRequest roomRequest = new BookingRoomRequest(customer.getIdCustomer(), null, null,
                    BookingOrigin.WEBSITE, request.notes(), request.rooms().stream()
                    .map(item -> new BookingRoomRequest.RoomItem(item.roomId(), item.checkIn(), item.checkOut())).toList(),
                    null, null, false, null);
            bookingRoomService.validateRequest(roomRequest);
        }
        if (request.pools() != null) for (var item : request.pools()) {
            BookingPoolRequest poolRequest = new BookingPoolRequest(customer.getIdCustomer(), null,
                    BookingOrigin.WEBSITE, request.notes(), new BookingPoolRequest.PoolItem(item.poolId(),
                    item.serviceId(), item.startsAt(), item.endsAt(), item.guestsCount(), item.rates().stream()
                    .map(rate -> new BookingPoolRequest.RateItem(rate.rateId(), rate.quantity())).toList()),
                    null, false, null);
            poolBookingService.validateRequest(poolRequest);
        }
        if (request.spaces() != null) for (var item : request.spaces()) {
            List<BookingSpaceRequest.BanquetItem> banquet = item.banquet() == null ? null : item.banquet().stream()
                    .map(line -> new BookingSpaceRequest.BanquetItem(line.menuTypeId(), line.persons())).toList();
            BookingSpaceRequest spaceRequest = new BookingSpaceRequest(customer.getIdCustomer(), null,
                    BookingOrigin.WEBSITE, request.notes(), new BookingSpaceRequest.SpaceItem(item.spaceId(),
                    item.eventTypeId(), item.eventDate(), item.guestsCount(), item.withCaterer()), banquet,
                    null, null, null, null, null, false, null);
            spaceBookingService.validateRequest(spaceRequest, null);
        }
        if (request.meetingRooms() != null && !request.meetingRooms().isEmpty()) {
            BookingMeetingRoomRequest meetingRequest = new BookingMeetingRoomRequest(customer.getIdCustomer(), null,
                    BookingOrigin.WEBSITE, request.notes(), request.meetingRooms().stream()
                    .map(item -> new BookingMeetingRoomRequest.MeetingRoomItem(item.roomId(), item.serviceId(),
                            item.date(), item.guestsCount())).toList(), null, false, null);
            meetingBookingService.validateRequest(meetingRequest);
        }

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setStatus(requiredBookingStatus("PENDING"));
        booking.setOrigin(BookingOrigin.WEBSITE);
        booking.setNotes(clean(request.notes()));
        booking = bookings.saveAndFlush(booking);
        BookingLineStatus lineStatus = requiredLineStatus("CONFIRMED");
        List<WebsiteBookingResponse.LineSummary> summaries = new ArrayList<>();

        if (request.rooms() != null) for (var item : request.rooms().stream()
                .sorted(Comparator.comparing(WebsiteBookingRequest.RoomItem::roomId)).toList()) {
            Room room = bookingRoomService.validateRoomForBooking(item.roomId(), item.checkIn(), item.checkOut());
            BigDecimal nightlyRate = bookingRoomService.findRoomNightRate(room, item.checkIn());
            BookingRoom line = new BookingRoom();
            line.setBooking(booking); line.setRoom(room); line.setCheckIn(item.checkIn());
            line.setCheckOut(item.checkOut()); line.setUnitPrice(nightlyRate); line.setStatus(lineStatus);
            line.setActive(true);
            BookingRoom saved = bookingRooms.saveAndFlush(line);
            long nights = item.checkOut().toEpochDay() - item.checkIn().toEpochDay();
            summaries.add(new WebsiteBookingResponse.LineSummary("ROOM", room.getRefRoom(),
                    nightlyRate.multiply(BigDecimal.valueOf(nights))));
            statusHistory.save(history(booking, "ROOM", saved.getIdBookingRoom().toString(), lineStatus.getCode()));
        }

        if (request.pools() != null) for (var item : request.pools().stream()
                .sorted(Comparator.comparing(WebsiteBookingRequest.PoolItem::poolId)).toList()) {
            addPoolLines(booking, lineStatus, item, summaries);
        }

        if (request.spaces() != null) for (var item : request.spaces().stream()
                .sorted(Comparator.comparing(WebsiteBookingRequest.SpaceItem::spaceId)).toList()) {
            addSpaceLine(booking, lineStatus, item, summaries);
        }

        if (request.meetingRooms() != null) for (var item : request.meetingRooms().stream()
                .sorted(Comparator.comparing(WebsiteBookingRequest.MeetingRoomItem::roomId)).toList()) {
            addMeetingRoomLine(booking, lineStatus, item, summaries);
        }

        addExtras(booking, request.extras(), request, summaries);
        statusHistory.save(history(booking, null, null, "PENDING"));

        BookingBalance balance = balances.findById(booking.getIdBooking())
                .orElseThrow(() -> new IllegalStateException("Le solde du dossier est introuvable."));
        WebsiteBookingResponse response = new WebsiteBookingResponse(booking.getIdBooking(), booking.getRef(), "PENDING",
                BookingOrigin.WEBSITE, balance.getTotal().add(balance.getDepositDue()), List.copyOf(summaries));
        // Même transaction : si la réservation est annulée (rollback), la notification l'est aussi.
        notifications.notifyWebsiteBooking(booking.getIdBooking(), "Nouvelle réservation en ligne " + booking.getRef(),
                bookingNotificationBody(customer, response));
        return response;
    }

    private static String bookingNotificationBody(Customer customer, WebsiteBookingResponse response) {
        String contact = Stream.of(customer.getEmail(), customer.getPhone())
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" · "));
        String lines = response.lines().stream()
                .map(line -> "• " + lineTypeLabel(line.type()) + (line.label() == null ? "" : " " + line.label()))
                .collect(Collectors.joining("\n"));
        return (customer.getFirstName() == null ? "" : customer.getFirstName() + " ") + customer.getLastName()
                + (contact.isEmpty() ? "" : " (" + contact + ")")
                + "\n\n" + lines + "\n\nTotal estimé : " + response.total().toPlainString() + " Ar — en attente de confirmation.";
    }

    private static String lineTypeLabel(String type) {
        return switch (type) {
            case "ROOM" -> "Chambre";
            case "POOL" -> "Piscine";
            case "SPACE" -> "Espace";
            case "MEETING_ROOM" -> "Salle de réunion";
            default -> "Prestation";
        };
    }

    private static void assignCustomerName(Customer customer, String submittedName) {
        String normalizedName = submittedName.trim().replaceAll("\\s+", " ");
        int lastSpace = normalizedName.lastIndexOf(' ');
        if (lastSpace < 0) {
            customer.setFirstName(normalizedName);
            customer.setLastName(normalizedName);
            return;
        }
        customer.setFirstName(normalizedName.substring(0, lastSpace));
        customer.setLastName(normalizedName.substring(lastSpace + 1));
    }

    private void addPoolLines(Booking booking, BookingLineStatus lineStatus,
            WebsiteBookingRequest.PoolItem item, List<WebsiteBookingResponse.LineSummary> summaries) {
        Pool pool = poolRepository.findForBooking(item.poolId())
                .orElseThrow(() -> new ResourceNotFoundException("Piscine introuvable."));
        PoolService service = poolServices.findById(item.serviceId())
                .orElseThrow(() -> new ResourceNotFoundException("Formule piscine introuvable."));
        boolean exclusive = Boolean.TRUE.equals(service.getIsExculusive());
        String code = service.getCode().toUpperCase(Locale.ROOT);
        if (!Set.of("ENTRY", "PRIVATE", "POOL_RESTAURANT").contains(code)
                || exclusive != "PRIVATE".equals(code)) {
            throw new ValidationException("La formule piscine n'est pas valide.");
        }
        poolBookingService.validateSlot(exclusive, item.startsAt(), item.endsAt());
        if (pool.getCapacity() != null && item.guestsCount() != null && item.guestsCount() > pool.getCapacity()) {
            throw new UnprocessableEntityException("La capacité de la piscine est insuffisante.");
        }
        LocalDate date = item.startsAt().atZoneSameInstant(HOTEL_ZONE).toLocalDate();
        if (date.isBefore(LocalDate.now(HOTEL_ZONE))) throw new ValidationException("La date de début ne peut pas être dans le passé.");
        poolBookingService.checkAvailability(pool, item.startsAt(), item.endsAt(), exclusive, date);

        boolean entry = "ENTRY".equals(code);
        boolean restaurant = "POOL_RESTAURANT".equals(code);
        if ((exclusive || restaurant) && (item.guestsCount() == null || item.guestsCount() < 1))
            throw new ValidationException("Le nombre de personnes est obligatoire pour cette formule.");
        if ((exclusive || restaurant) && item.rates().size() != 1)
            throw new ValidationException("Cette formule exige une seule ligne tarifaire.");
        int guests = item.guestsCount() == null ? 0 : item.guestsCount();
        Set<Long> seenRates = new HashSet<>();
        Set<String> ageRanges = new HashSet<>();
        int entryGuests = 0;
        for (var requestedRate : item.rates()) {
            if (!seenRates.add(requestedRate.rateId())) throw new ValidationException("Un tarif piscine est répété.");
            PoolRate rate = poolBookingService.resolveRate(requestedRate.rateId(), pool, service, date,
                    "pool.rates[" + requestedRate.rateId() + "]");
            if (entry) {
                if (rate.getIsMealIncluded() != null || (rate.getMinAge() == null && rate.getMaxAge() == null))
                    throw new ValidationException("L'entrée simple exige un tarif par tranche d'âge.");
                if (!ageRanges.add(rate.getMinAge() + ":" + rate.getMaxAge()))
                    throw new ValidationException("Les tranches d'âge doivent être distinctes.");
                entryGuests += requestedRate.quantity();
            } else if (rate.getIsMealIncluded() == null || rate.getMinAge() != null || rate.getMaxAge() != null) {
                throw new ValidationException("Cette formule exige un tarif avec/sans repas, sans tranche d'âge.");
            }
            if (exclusive && requestedRate.quantity() != 1) throw new ValidationException("La quantité d'une privatisation est fixe.");
            int quantity = poolBookingService.quantityFor(rate, requestedRate.quantity(), guests,
                    item.startsAt(), item.endsAt(), exclusive);
            BookingPool line = new BookingPool();
            line.setBooking(booking); line.setPool(pool); line.setPoolService(service); line.setPoolRate(rate);
            line.setStartsAt(item.startsAt()); line.setEndsAt(exclusive ? item.endsAt() : null);
            line.setGuestsCount(guests); line.setQuantity(quantity); line.setUnitPrice(rate.getAmount());
            line.setStatus(lineStatus); line.setActive(true);
            BookingPool saved = bookingPools.saveAndFlush(line);
            statusHistory.save(history(booking, "POOL", saved.getIdBookingPool().toString(), lineStatus.getCode()));
            summaries.add(new WebsiteBookingResponse.LineSummary("POOL", pool.getName(),
                    rate.getAmount().multiply(BigDecimal.valueOf(quantity))));
        }
        if (entry) {
            if (item.guestsCount() != null && item.guestsCount() != entryGuests)
                throw new ValidationException("Le nombre de personnes doit correspondre à la somme des entrées.");
            guests = entryGuests;
        }
        if (guests < 1) throw new ValidationException("Sélectionnez au moins une personne.");
        if (pool.getCapacity() != null && guests > pool.getCapacity())
            throw new UnprocessableEntityException("La capacité de la piscine est insuffisante.");
    }

    private void addSpaceLine(Booking booking, BookingLineStatus lineStatus,
            WebsiteBookingRequest.SpaceItem item, List<WebsiteBookingResponse.LineSummary> summaries) {
        Space space = spaceRepository.findForBooking(item.spaceId())
                .orElseThrow(() -> new ResourceNotFoundException("Espace introuvable."));
        if (space.getCapacity() != null && item.guestsCount() > space.getCapacity())
            throw new UnprocessableEntityException("La capacité de l'espace est insuffisante.");
        if (bookingSpaces.existsActiveBookingForSpaceAndDate(space.getIdSpace(), item.eventDate()))
            throw new ConflictException("SPACE_UNAVAILABLE", "Cet espace est déjà réservé à cette date.");
        SpaceEvent event = item.eventTypeId() == null ? null : spaceEvents.findById(item.eventTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Type d'événement introuvable."));
        SpaceRate rate = spaceBookingService.findSpaceRate(space, item.eventDate(), item.guestsCount());
        int quantity = spaceBookingService.quantityForSpaceRate(rate, item.guestsCount());
        BookingSpace line = new BookingSpace();
        line.setBooking(booking); line.setSpace(space); line.setEventType(event); line.setEventDate(item.eventDate());
        line.setGuestsCount(item.guestsCount()); line.setUnit(rate.getUnit()); line.setQuantity(quantity);
        line.setUnitPrice(rate.getAmount()); line.setWithCaterer(item.withCaterer());
        line.setStatus(lineStatus); line.setActive(true);
        BookingSpace savedSpace = bookingSpaces.saveAndFlush(line);
        statusHistory.save(history(booking, "SPACE", savedSpace.getIdBookingSpace().toString(), lineStatus.getCode()));
        summaries.add(new WebsiteBookingResponse.LineSummary("SPACE", space.getName(),
                rate.getAmount().multiply(BigDecimal.valueOf(quantity))));

        List<BookingSpaceRequest.BanquetItem> banquetItems = item.banquet() == null ? null : item.banquet().stream()
                .map(banquet -> new BookingSpaceRequest.BanquetItem(banquet.menuTypeId(), banquet.persons())).toList();
        List<BanquetRate> resolvedBanquetRates = spaceBookingService.resolveBanquetRates(
                banquetItems, item.eventDate(), item.guestsCount());
        for (int index = 0; index < resolvedBanquetRates.size(); index++) {
            BanquetRate banquetRate = resolvedBanquetRates.get(index);
            int persons = banquetItems.get(index).persons();
            BookingCharge charge = new BookingCharge();
            charge.setBooking(booking); charge.setBanquetRate(banquetRate);
            charge.setLabel(banquetRate.getMenuType().getName()); charge.setQuantity(persons);
            charge.setUnitPrice(banquetRate.getAmount()); charge.setDeposit(false);
            charges.saveAndFlush(charge);
            summaries.add(new WebsiteBookingResponse.LineSummary("BANQUET", banquetRate.getMenuType().getName(),
                    banquetRate.getAmount().multiply(BigDecimal.valueOf(persons))));
        }
    }

    private void addMeetingRoomLine(Booking booking, BookingLineStatus lineStatus,
            WebsiteBookingRequest.MeetingRoomItem item, List<WebsiteBookingResponse.LineSummary> summaries) {
        BookingMeetingRoomRequest.MeetingRoomItem requestItem = new BookingMeetingRoomRequest.MeetingRoomItem(
                item.roomId(), item.serviceId(), item.date(), item.guestsCount());
        BookingMeetingRoomService.ResolvedMeetingLine resolved = meetingBookingService
                .resolveWebsiteBookingLine(requestItem, "meetingRooms");
        MeetingRoom room = resolved.room();
        BookingMeetingRoom line = new BookingMeetingRoom();
        line.setBooking(booking); line.setMeetingRoom(room); line.setMeetingRoomService(resolved.service());
        line.setServiceDate(item.date()); line.setGuestsCount(item.guestsCount()); line.setQuantity(resolved.quantity());
        line.setUnitPrice(resolved.rate().getAmount()); line.setStatus(lineStatus); line.setActive(true);
        BookingMeetingRoom savedMeeting = bookingMeetingRooms.saveAndFlush(line);
        statusHistory.save(history(booking, "MEETING_ROOM", savedMeeting.getIdBookingMeetingRoom().toString(), lineStatus.getCode()));
        summaries.add(new WebsiteBookingResponse.LineSummary("MEETING_ROOM", room.getName(),
                resolved.rate().getAmount().multiply(BigDecimal.valueOf(resolved.quantity()))));
    }

    private void addExtras(Booking booking, List<WebsiteBookingRequest.ExtraItem> extras,
            WebsiteBookingRequest request, List<WebsiteBookingResponse.LineSummary> summaries) {
        if (extras == null) return;
        LocalDate rateDate = request.rooms() != null && !request.rooms().isEmpty()
                ? request.rooms().get(0).checkIn()
                : request.spaces() != null && !request.spaces().isEmpty() ? request.spaces().get(0).eventDate()
                : request.pools() != null && !request.pools().isEmpty()
                    ? request.pools().get(0).startsAt().atZoneSameInstant(HOTEL_ZONE).toLocalDate()
                    : request.meetingRooms().get(0).date();
        for (var item : extras) {
            BookingCharge charge = new BookingCharge();
            charge.setBooking(booking); charge.setQuantity(item.quantity()); charge.setDeposit(false);
            if (item.additionalServiceId() != null) {
                AdditionalService service = additionalServices.findById(item.additionalServiceId())
                        .filter(AdditionalService::isActive)
                        .orElseThrow(() -> new ResourceNotFoundException("Service additionnel actif introuvable."));
                if (service.isDeposit()) throw new ValidationException("La caution ne peut pas être demandée dans une réservation publique.");
                String scope = service.getScope() == null ? "" : service.getScope().getCode().toUpperCase(Locale.ROOT);
                boolean validScope = switch (scope) {
                    case "ROOM" -> request.rooms() != null && !request.rooms().isEmpty();
                    case "POOL" -> request.pools() != null && !request.pools().isEmpty();
                    case "SPACE" -> request.spaces() != null && !request.spaces().isEmpty();
                    case "MEETING_ROOM" -> request.meetingRooms() != null && !request.meetingRooms().isEmpty();
                    case "GENERAL" -> true;
                    default -> false;
                };
                if (!validScope) throw new ValidationException("Ce service ne s'applique pas aux prestations sélectionnées.");
                boolean spaceScoped = "SPACE".equals(scope);
                boolean withCaterer = spaceScoped && request.spaces() != null && request.spaces().stream()
                        .anyMatch(WebsiteBookingRequest.SpaceItem::withCaterer);
                CateringCondition condition = service.getCateringCondition();
                if (spaceScoped && ((withCaterer && condition == CateringCondition.WITHOUT_CATERER)
                        || (!withCaterer && condition == CateringCondition.WITH_CATERER))
                )
                    throw new ValidationException("Ce service est incompatible avec le mode traiteur sélectionné.");
                charge.setAdditionalService(service); charge.setLabel(service.getName()); charge.setUnitPrice(service.getPrice());
                boolean included = spaceScoped && withCaterer && service.isFreeWithCaterer();
                charge.setIncluded(included);
                summaries.add(new WebsiteBookingResponse.LineSummary("EXTRA", service.getName(),
                        included ? BigDecimal.ZERO : service.getPrice().multiply(BigDecimal.valueOf(item.quantity()))));
            } else {
                MenuItem menuItem = menuItems.findById(item.menuItemId())
                        .filter(m -> Boolean.TRUE.equals(m.getActive()))
                        .orElseThrow(() -> new ResourceNotFoundException("Article de menu actif introuvable."));
                MenuItemRate rate = menuItemRates.findApplicableByMenuItem(menuItem.getIdMenuItem(), rateDate);
                if (rate == null) throw new UnprocessableEntityException("NO_TARIFF", "Aucun tarif applicable pour l'article de menu.");
                charge.setMenuItem(menuItem); charge.setLabel(menuItem.getName()); charge.setUnitPrice(rate.getAmount());
                summaries.add(new WebsiteBookingResponse.LineSummary("MENU", menuItem.getName(),
                        rate.getAmount().multiply(BigDecimal.valueOf(item.quantity()))));
            }
            charges.saveAndFlush(charge);
        }
    }

    private BookingStatus requiredBookingStatus(String code) {
        BookingStatus status = bookingStatuses.findByCode(code);
        if (status == null) throw new IllegalStateException("Statut de réservation manquant : " + code);
        return status;
    }

    private BookingLineStatus requiredLineStatus(String code) {
        BookingLineStatus status = lineStatuses.findByCode(code);
        if (status == null) throw new IllegalStateException("Statut de ligne manquant : " + code);
        return status;
    }

    private BookingStatusHistory history(Booking booking, String lineType, String lineId, String status) {
        BookingStatusHistory history = new BookingStatusHistory();
        history.setBooking(booking); history.setLineType(lineType); history.setLineId(lineId);
        history.setNewStatusCode(status);
        return history;
    }

    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

}
