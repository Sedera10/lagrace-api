package mg.lagrace.api.reset;

import static mg.lagrace.api.reset.ResetModels.*;

import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import mg.lagrace.api.exceptions.ValidationException;

@Service
public class ResetService {
    private record TableRule(String name, String dateColumn, String identityColumn) {}

    private static final Map<ResetModule, List<TableRule>> TABLES = Map.of(
        ResetModule.EMPLOYEE, rules("leave_request:created_at:id_leave_request", "document:employee.created_at:id_document", "employee:created_at:id_employee"),
        ResetModule.CUSTOMER, rules("customer_tag_link:assigned_at:null", "customer_note:created_at:id_note", "customer_change_log:changed_at:id_change", "customer_merge_log:merged_at:id_merge", "customer:created_at:id_customer"),
        ResetModule.CATALOG, rules(
            "room_status_history:changed_at:id_history", "room_rate:created_at:id_rate", "room_type_equipment:null:null",
            "room_photo:created_at:id_photo", "room:created_at:id_room", "room_type:created_at:id_type",
            "room_category:null:id_category", "equipment:created_at:id_equipment",
            "pool_rate:created_at:id_rate", "pool_service:null:id_service", "pool:created_at:id_pool",
            "meeting_room_rate:created_at:id_rate", "meeting_room_service:null:id_service", "meeting_room:created_at:id_meeting_room",
            "space_rate:created_at:id_rate", "space_event:null:id_event", "space:created_at:id_space",
            "banquet_rate:created_at:id_rate", "banquet_menu_type:null:id_menu_type",
            "additional_service:null:id_service", "menu_item_rate:created_at:id_rate", "menu_item:created_at:id_menu_item", "menu_category:null:id_menu_category"),
        ResetModule.BOOKINGS, rules(
            "booking_change_log:changed_at:id_change", "booking_status_history:changed_at:id_history",
            "booking_room:created_at:id_booking_room", "booking_pool:created_at:id_booking_pool", "booking_space:created_at:id_booking_space",
            "booking_meeting_room:created_at:id_booking_meeting_room", "booking_charge:created_at:id_charge", "booking_other:created_at:id_other",
            "payment:paid_at:id_payment", "booking:created_at:id_booking"),
        ResetModule.INVOICING, rules("invoice_line:invoice.created_at:id_invoice_line", "invoice:created_at:id_invoice", "invoice_number_counter:null:null"),
        ResetModule.VISITS, rules("visit:started_at:id_visit", "visitor:created_at:id_visitor")
    );

    private static final Map<ResetModule, Set<ResetModule>> DEPENDENCIES = Map.of(
        ResetModule.EMPLOYEE, Set.of(ResetModule.PHOTOS),
        ResetModule.CUSTOMER, Set.of(ResetModule.BOOKINGS),
        ResetModule.CATALOG, Set.of(ResetModule.BOOKINGS),
        ResetModule.BOOKINGS, Set.of(ResetModule.INVOICING),
        ResetModule.INVOICING, Set.of(), ResetModule.PHOTOS, Set.of(), ResetModule.VISITS, Set.of()
    );
    private static final Set<String> CATALOG_PHOTO_TYPES = Set.of("ROOM", "ROOM_TYPE", "SPACE", "POOL");
    private static final Set<String> PROTECTED_PHOTO_TYPES = Set.of("USER");
    private static final String DEFAULT_BEFORE_DATE = "2026-02-01";

    private final JdbcTemplate jdbc;
    private final Cloudinary cloudinary;
    private final Environment environment;
    private final boolean enabled;
    private final long walkInCustomerId;

    public ResetService(JdbcTemplate jdbc, Cloudinary cloudinary, Environment environment,
            @Value("${app.reset.enabled:false}") boolean enabled,
            @Value("${customer.walk-in-customer-id:1}") long walkInCustomerId) {
        this.jdbc = jdbc;
        this.cloudinary = cloudinary;
        this.environment = environment;
        this.enabled = enabled;
        this.walkInCustomerId = walkInCustomerId;
    }

    @Transactional(readOnly = true)
    public PreviewResponse preview(PreviewRequest request, String actor) {
        requireAccess(actor);
        validate(request == null ? null : request.modules(), request == null ? null : request.mode(),
                request == null ? null : request.beforeDate());
        Set<ResetModule> affected = expand(request.modules());
        Map<String, String> blocked = blockedReasons(affected);
        List<TableCount> counts = countRows(affected, request.mode(), request.beforeDate(), request.modules());
        String phrase = phrase(affected);
        return new PreviewResponse(List.copyOf(request.modules()), List.copyOf(affected), request.mode(),
                request.mode() == Mode.BEFORE_DATE ? effectiveDate(request.beforeDate()) : null,
                phrase, enabled, blocked.isEmpty(), counts, blocked);
    }

    @Transactional
    public ExecutionResponse execute(ExecuteRequest request, String actor) {
        requireAccess(actor);
        validate(request == null ? null : request.modules(), request == null ? null : request.mode(),
                request == null ? null : request.beforeDate());
        if (!enabled) throw new ValidationException("La rÃ©initialisation est dÃ©sactivÃ©e par la configuration.");
        Set<ResetModule> affected = expand(request.modules());
        Map<String, String> blocked = blockedReasons(affected);
        if (!blocked.isEmpty()) throw new ValidationException(String.join(" ", blocked.values()));
        String expectedPhrase = phrase(affected);
        if (!expectedPhrase.equals(request.confirmation()))
            throw new ValidationException("La phrase de confirmation ne correspond pas aux modules concernÃ©s.", "confirmation");

        Mode mode = request.mode();
        LocalDate beforeDate = mode == Mode.BEFORE_DATE ? effectiveDate(request.beforeDate()) : null;
        List<String> photoTypes = photoTypes(request.modules());
        Map<String, Long> deleted = new LinkedHashMap<>();
        List<TableRule> selected = selectedTables(affected, mode, beforeDate);
        lockTargets(selected, photoTypes);

        if (!photoTypes.isEmpty()) {
            deleteCloudinaryPhotos(photoTypes, beforeDate);
            deletePhotoRows(photoTypes, beforeDate, deleted);
        }

        List<TableRule> deleteOrder = foreignKeyDeleteOrder(selected);
        if (mode == Mode.BEFORE_DATE) {
            for (TableRule table : deleteOrder) deleted.put(table.name(), deleteTable(table, mode, beforeDate));
        } else {
            for (TableRule table : deleteOrder) deleted.put(table.name(), countTable(table, mode, beforeDate));
            String truncateList = deleteOrder.stream().map(table -> "public." + table.name()).collect(Collectors.joining(", "));
            if (!truncateList.isBlank()) jdbc.execute("TRUNCATE TABLE " + truncateList + " RESTART IDENTITY");
        }

        if (mode != Mode.BEFORE_DATE) {
            resetOwnedSequences(selected);
            resetCustomReferenceSequences(affected);
            if (!photoTypes.isEmpty()) resetSequence("photo", "id_photo");
            if (photoTypes.stream().anyMatch(CATALOG_PHOTO_TYPES::contains)) resetSequence("room_photo", "id_photo");
        }
        if (request.modules().contains(ResetModule.CUSTOMER)) restoreWalkInCustomer();

        long actorId = jdbc.queryForObject("SELECT id_user FROM users WHERE username=?", Long.class, actor);
        Long auditId = jdbc.queryForObject("INSERT INTO data_reset_log(actor_user_id, modules, mode, before_date, deleted_rows) " +
                "VALUES (?, ?, ?, ?, ?::jsonb) RETURNING id_reset", Long.class,
                actorId, affected.stream().map(Enum::name).sorted().collect(Collectors.joining(",")), mode.name(), beforeDate,
                new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(deleted).toString());
        return new ExecutionResponse(List.copyOf(affected), mode, beforeDate, Map.copyOf(deleted), auditId,
                OffsetDateTime.now().toString());
    }

    private void requireAccess(String actor) {
        if (actor == null || actor.isBlank()) throw new AccessDeniedException("ACCESS_MANAGE requis.");
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users u JOIN user_role ur ON ur.user_id=u.id_user AND ur.is_active " +
                "JOIN role_permission rp ON rp.role_id=ur.role_id AND rp.is_active " +
                "WHERE u.username=? AND u.is_active AND rp.permission_code='ACCESS_MANAGE'", Integer.class, actor);
        if (count == null || count == 0) throw new AccessDeniedException("ACCESS_MANAGE requis.");
    }

    private void validate(Set<ResetModule> modules, Mode mode, LocalDate date) {
        if (modules == null || modules.isEmpty() || mode == null)
            throw new ValidationException("Select at least one module and mode.");
        if (mode == Mode.BEFORE_DATE && effectiveDate(date).isAfter(LocalDate.now()))
            throw new ValidationException("La date limite ne peut pas Ãªtre dans le futur.", "beforeDate");
    }

    private Set<ResetModule> expand(Set<ResetModule> requested) {
        LinkedHashSet<ResetModule> result = new LinkedHashSet<>();
        ArrayDeque<ResetModule> pending = new ArrayDeque<>(requested.stream().sorted().toList());
        while (!pending.isEmpty()) {
            ResetModule current = pending.removeFirst();
            if (!result.add(current)) continue;
            DEPENDENCIES.getOrDefault(current, Set.of()).stream().sorted().forEach(pending::addLast);
        }
        return result;
    }

    private Map<String, String> blockedReasons(Set<ResetModule> modules) {
        Map<String, String> result = new LinkedHashMap<>();
        if (!enabled) result.put("disabled", "La rÃ©initialisation est dÃ©sactivÃ©e cÃ´tÃ© serveur.");
        if (isProduction() && modules.contains(ResetModule.INVOICING))
            result.put("production-invoicing", "La facturation est interdite en production; les dÃ©pendances de cette sÃ©lection incluent la facturation.");
        return result;
    }

    private boolean isProduction() {
        return Arrays.stream(environment.getActiveProfiles()).anyMatch(profile -> profile.equalsIgnoreCase("prod")
                || profile.equalsIgnoreCase("production"));
    }

    private List<TableCount> countRows(Set<ResetModule> modules, Mode mode, LocalDate date, Set<ResetModule> requested) {
        List<TableCount> result = new ArrayList<>();
        for (TableRule table : selectedTables(modules, mode, effectiveDate(date))) {
            if (mode == Mode.BEFORE_DATE && table.dateColumn() == null) continue;
            result.add(new TableCount(table.name(), countTable(table, mode, effectiveDate(date)), mode == Mode.BEFORE_DATE));
        }
        List<String> types = photoTypes(requested);
        if (!types.isEmpty()) {
            String filter = "item_type IN ('" + String.join("','", types) + "')";
            if (mode == Mode.BEFORE_DATE) filter += " AND created_at < ?";
            Long photoCount = mode == Mode.BEFORE_DATE
                    ? jdbc.queryForObject("SELECT COUNT(*) FROM public.photo WHERE " + filter, Long.class, effectiveDate(date))
                    : jdbc.queryForObject("SELECT COUNT(*) FROM public.photo WHERE " + filter, Long.class);
            result.add(new TableCount("photo", photoCount == null ? 0 : photoCount, mode == Mode.BEFORE_DATE));
            if (types.stream().anyMatch(CATALOG_PHOTO_TYPES::contains)) {
                Long legacyPhotoCount = mode == Mode.BEFORE_DATE
                        ? jdbc.queryForObject("SELECT COUNT(*) FROM public.room_photo WHERE created_at < ?", Long.class, effectiveDate(date))
                        : jdbc.queryForObject("SELECT COUNT(*) FROM public.room_photo", Long.class);
                result.add(new TableCount("room_photo", legacyPhotoCount == null ? 0 : legacyPhotoCount,
                        mode == Mode.BEFORE_DATE));
            }
        }
        return result.stream().sorted(Comparator.comparing(TableCount::table)).toList();
    }

    private List<TableRule> selectedTables(Set<ResetModule> modules, Mode mode, LocalDate date) {
        return modules.stream().filter(m -> m != ResetModule.PHOTOS).flatMap(m -> TABLES.getOrDefault(m, List.of()).stream())
                .distinct().filter(table -> mode != Mode.BEFORE_DATE || table.dateColumn() != null).toList();
    }

    private List<String> photoTypes(Set<ResetModule> requested) {
        if (requested.contains(ResetModule.PHOTOS)) return List.of("ROOM", "ROOM_TYPE", "SPACE", "POOL", "EMPLOYEE");
        LinkedHashSet<String> types = new LinkedHashSet<>();
        if (requested.contains(ResetModule.EMPLOYEE)) types.add("EMPLOYEE");
        if (requested.contains(ResetModule.CATALOG)) types.addAll(CATALOG_PHOTO_TYPES);
        return types.stream().filter(type -> !PROTECTED_PHOTO_TYPES.contains(type)).sorted().toList();
    }

    private void deleteCloudinaryPhotos(List<String> types, LocalDate date) {
        List<CloudAsset> assets = new ArrayList<>();
        String predicate = "item_type IN ('" + String.join("','", types) + "')";
        if (date != null) predicate += " AND created_at < ?";
        List<Object> args = date == null ? List.of() : List.of(date);
        RowCallbackHandler photoRows = rs -> assets.add(new CloudAsset(rs.getString(1)));
        jdbc.query("SELECT public_id FROM public.photo WHERE " + predicate, photoRows, args.toArray());
        if (types.stream().anyMatch(CATALOG_PHOTO_TYPES::contains)) {
            RowCallbackHandler legacyPhotoRows = rs -> assets.add(new CloudAsset(rs.getString(1)));
            jdbc.query("SELECT public_id FROM public.room_photo WHERE " + datePredicate("created_at", date),
                    legacyPhotoRows, date == null ? new Object[]{} : new Object[]{date});
        }
        for (CloudAsset asset : assets) {
            try {
                Map<?, ?> response = cloudinary.uploader().destroy(asset.publicId(), ObjectUtils.asMap("resource_type", "image", "invalidate", true));
                String status = (String) response.get("result");
                if (!"ok".equals(status) && !"not found".equals(status))
                    throw new IllegalStateException("Suppression Cloudinary refusÃ©e : " + status);
            } catch (IOException ex) {
                throw new IllegalStateException("Impossible de supprimer les photos Cloudinary.", ex);
            }
        }
    }

    private void lockTargets(List<TableRule> tables, List<String> photoTypes) {
        Set<String> names = tables.stream().map(TableRule::name).collect(Collectors.toCollection(LinkedHashSet::new));
        if (!photoTypes.isEmpty()) names.add("photo");
        if (photoTypes.stream().anyMatch(CATALOG_PHOTO_TYPES::contains)) names.add("room_photo");
        if (names.isEmpty()) return;
        String targets = names.stream().sorted().map(name -> "public." + name).collect(Collectors.joining(", "));
        jdbc.execute("LOCK TABLE " + targets + " IN ACCESS EXCLUSIVE MODE");
    }

    private record CloudAsset(String publicId) {}

    private void deletePhotoRows(List<String> types, LocalDate date, Map<String, Long> deleted) {
        String predicate = "item_type IN ('" + String.join("','", types) + "')";
        Object[] args = date == null ? new Object[]{} : new Object[]{date};
        String dateFilter = date == null ? "" : " AND created_at < ?";
        deleted.put("photo", (long) jdbc.update("DELETE FROM public.photo WHERE " + predicate + dateFilter, args));
        if (types.stream().anyMatch(CATALOG_PHOTO_TYPES::contains))
            deleted.put("room_photo", (long) jdbc.update("DELETE FROM public.room_photo WHERE " + datePredicate("created_at", date), args));
    }

    private String datePredicate(String column, LocalDate date) { return date == null ? "TRUE" : column + " < ?"; }

    private long countTable(TableRule table, Mode mode, LocalDate date) {
        String sql;
        if (mode != Mode.BEFORE_DATE) sql = "SELECT COUNT(*) FROM public." + table.name();
        else if (table.dateColumn().equals("employee.created_at"))
            sql = "SELECT COUNT(*) FROM public.document d JOIN public.employee e ON e.id_employee=d.employee_id WHERE e.created_at < ?";
        else if (table.dateColumn().equals("invoice.created_at"))
            sql = "SELECT COUNT(*) FROM public.invoice_line l JOIN public.invoice i ON i.id_invoice=l.invoice_id WHERE i.created_at < ?";
        else if (table.name().equals("visitor"))
            sql = "SELECT COUNT(*) FROM public.visitor v WHERE v.created_at < ? AND NOT EXISTS " +
                    "(SELECT 1 FROM public.visit recent WHERE recent.visitor_id=v.id_visitor AND recent.started_at >= ?)";
        else sql = "SELECT COUNT(*) FROM public." + table.name() + dateClause(table, mode);
        Long count = mode != Mode.BEFORE_DATE ? jdbc.queryForObject(sql, Long.class)
                : table.name().equals("visitor") ? jdbc.queryForObject(sql, Long.class, date, date)
                : jdbc.queryForObject(sql, Long.class, dateArgs(table, mode, date));
        return count == null ? 0 : count;
    }

    private long deleteTable(TableRule table, Mode mode, LocalDate date) {
        if (mode == Mode.BEFORE_DATE && table.dateColumn().equals("employee.created_at"))
            return jdbc.update("DELETE FROM public.document d USING public.employee e WHERE e.id_employee=d.employee_id AND e.created_at < ?", date);
        if (mode == Mode.BEFORE_DATE && table.dateColumn().equals("invoice.created_at"))
            return jdbc.update("DELETE FROM public.invoice_line l USING public.invoice i WHERE i.id_invoice=l.invoice_id AND i.created_at < ?", date);
        if (mode == Mode.BEFORE_DATE && table.name().equals("visitor"))
            return jdbc.update("DELETE FROM public.visitor v WHERE v.created_at < ? AND NOT EXISTS " +
                    "(SELECT 1 FROM public.visit recent WHERE recent.visitor_id=v.id_visitor AND recent.started_at >= ?)", date, date);
        return jdbc.update("DELETE FROM public." + table.name() + dateClause(table, mode), dateArgs(table, mode, date));
    }

    private String dateClause(TableRule table, Mode mode) {
        if (mode != Mode.BEFORE_DATE) return "";
        if (table.dateColumn().equals("employee.created_at") || table.dateColumn().equals("invoice.created_at")) return "";
        return table.name().equals("customer")
                ? " WHERE " + table.dateColumn() + " < ? AND id_customer <> ?"
                : " WHERE " + table.dateColumn() + " < ?";
    }
    private Object[] dateArgs(TableRule table, Mode mode, LocalDate date) {
        if (mode != Mode.BEFORE_DATE) return new Object[]{};
        if (table.dateColumn().equals("employee.created_at") || table.dateColumn().equals("invoice.created_at")) return new Object[]{date};
        return table.name().equals("customer") ? new Object[]{date, walkInCustomerId} : new Object[]{date};
    }

    private List<TableRule> foreignKeyDeleteOrder(List<TableRule> tables) {
        Set<String> names = tables.stream().map(TableRule::name).collect(Collectors.toSet());
        Map<String, Set<String>> childrenByParent = new HashMap<>();
        Map<String, Integer> childCounts = new HashMap<>();
        names.forEach(name -> childCounts.put(name, 0));
        jdbc.query("SELECT child.relname, parent.relname FROM pg_constraint fk " +
                "JOIN pg_class child ON child.oid=fk.conrelid JOIN pg_namespace cn ON cn.oid=child.relnamespace " +
                "JOIN pg_class parent ON parent.oid=fk.confrelid JOIN pg_namespace pn ON pn.oid=parent.relnamespace " +
                "WHERE fk.contype='f' AND cn.nspname='public' AND pn.nspname='public'",
                rs -> {
                    String child = rs.getString(1), parent = rs.getString(2);
                    if (names.contains(child) && names.contains(parent) && !child.equals(parent)) {
                        if (childrenByParent.computeIfAbsent(parent, ignored -> new HashSet<>()).add(child))
                            childCounts.compute(child, (ignored, count) -> count + 1);
                    }
                });
        ArrayDeque<String> ready = new ArrayDeque<>(names.stream().filter(name -> childCounts.get(name) == 0).sorted().toList());
        List<String> order = new ArrayList<>();
        while (!ready.isEmpty()) {
            String child = ready.removeFirst(); order.add(child);
            for (String parent : names) {
                if (childrenByParent.getOrDefault(parent, Set.of()).contains(child)) {
                    int remaining = childCounts.compute(parent, (ignored, count) -> count - 1);
                    if (remaining == 0) ready.addLast(parent);
                }
            }
        }
        if (order.size() != names.size()) throw new IllegalStateException("DÃ©pendance cyclique entre tables de rÃ©initialisation.");
        Map<String, TableRule> byName = tables.stream().collect(Collectors.toMap(TableRule::name, rule -> rule));
        return order.stream().map(byName::get).toList();
    }

    private void resetOwnedSequences(List<TableRule> tables) {
        for (TableRule table : tables) {
            List<String> identityColumns = jdbc.query("SELECT column_name FROM information_schema.columns WHERE table_schema='public' " +
                    "AND table_name=? AND (is_identity='YES' OR column_default LIKE 'nextval(%')", (rs, row) -> rs.getString(1), table.name());
            for (String column : identityColumns) {
                String sequence = jdbc.queryForObject("SELECT pg_get_serial_sequence(?, ?)", String.class, "public." + table.name(), column);
                if (sequence == null) continue;
                Long max = jdbc.queryForObject("SELECT MAX(" + column + ") FROM public." + table.name(), Long.class);
                if (max == null) jdbc.queryForObject("SELECT setval(?::regclass, 1, false)", Long.class, sequence);
                else jdbc.queryForObject("SELECT setval(?::regclass, ?, true)", Long.class, sequence, max);
            }
        }
    }

    private void restoreWalkInCustomer() {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM customer WHERE id_customer=?", Integer.class, walkInCustomerId);
        if (exists != null && exists > 0) return;
        jdbc.update("INSERT INTO customer(id_customer, lastname) OVERRIDING SYSTEM VALUE VALUES (?, 'Client de passage')", walkInCustomerId);
        jdbc.queryForObject("SELECT setval(pg_get_serial_sequence('public.customer','id_customer'), " +
                "GREATEST((SELECT COALESCE(MAX(id_customer),1) FROM customer),1), true)", Long.class);
    }

    private void resetSequence(String table, String column) {
        String sequence = jdbc.queryForObject("SELECT pg_get_serial_sequence(?, ?)", String.class, "public." + table, column);
        if (sequence == null) return;
        Long max = jdbc.queryForObject("SELECT MAX(" + column + ") FROM public." + table, Long.class);
        if (max == null) jdbc.queryForObject("SELECT setval(?::regclass, 1, false)", Long.class, sequence);
        else jdbc.queryForObject("SELECT setval(?::regclass, ?, true)", Long.class, sequence, max);
    }

    private void resetCustomReferenceSequences(Set<ResetModule> modules) {
        if (modules.contains(ResetModule.CUSTOMER)) restart("seq_ref_customer");
        if (modules.contains(ResetModule.BOOKINGS)) {
            for (String sequence : List.of("seq_ref_booking", "seq_ref_room", "seq_ref_pool", "seq_ref_meeting",
                    "seq_ref_space", "seq_ref_charge", "seq_ref_other")) restart(sequence);
        }
    }

    private void restart(String sequence) {
        jdbc.queryForObject("SELECT setval('public." + sequence + "', 1, false)", Long.class);
    }

    private LocalDate effectiveDate(LocalDate date) { return date == null ? LocalDate.parse(DEFAULT_BEFORE_DATE) : date; }
    private String phrase(Set<ResetModule> modules) { return "\u0052\u00C9INITIALISER " + modules.stream().map(Enum::name).sorted().collect(Collectors.joining(" ")); }

    private static List<TableRule> rules(String... values) {
        return Arrays.stream(values).map(value -> {
            String[] parts = value.split(":");
            return new TableRule(parts[0], "null".equals(parts[1]) ? null : parts[1], "null".equals(parts[2]) ? null : parts[2]);
        }).toList();
    }
}

