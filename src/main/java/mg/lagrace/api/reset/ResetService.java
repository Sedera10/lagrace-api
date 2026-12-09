package mg.lagrace.api.reset;

import static mg.lagrace.api.reset.ResetModels.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import mg.lagrace.api.exceptions.ValidationException;

@Service
public class ResetService {
    private static final Logger log = LoggerFactory.getLogger(ResetService.class);

    private record TableRule(String name, String dateColumn, String identityColumn) {}

    private static final Map<ResetModule, List<TableRule>> TABLES = Map.of(
        ResetModule.EMPLOYEE, rules("leave_request:created_at:id_leave_request", "document:employee.created_at:id_document", "employee:created_at:id_employee"),
        ResetModule.CUSTOMER, rules("customer_tag_link:assigned_at:null", "customer_note:created_at:id_note", "customer_change_log:changed_at:id_change", "customer_merge_log:merged_at:id_merge",
            "client_web_session:created_at:null", "contact_message:created_at:id_contact_message", "customer:created_at:id_customer"),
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
            "payment:paid_at:id_payment", "notification:created_at:id_notification", "booking:created_at:id_booking"),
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
    /** Séquences de référence (trigger fn_set_ref) à redémarrer quand la table qui les utilise est vidée. */
    private static final Map<ResetModule, List<String>> REFERENCE_SEQUENCES = Map.of(
        ResetModule.CUSTOMER, List.of("seq_ref_customer"),
        ResetModule.BOOKINGS, List.of("seq_ref_booking", "seq_ref_room", "seq_ref_pool", "seq_ref_meeting",
                "seq_ref_space", "seq_ref_charge", "seq_ref_other")
    );
    private static final Set<String> CATALOG_PHOTO_TYPES = Set.of("ROOM", "ROOM_TYPE", "SPACE", "POOL");
    private static final Set<String> PROTECTED_PHOTO_TYPES = Set.of("USER");
    /** Données de référence recréées par le mode « Réinitialiser » pour le module Catalogue (extrait de Init.sql). */
    private static final String CATALOG_SEED_SCRIPT = "db/reset/catalog-seed.sql";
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
        if (!enabled) throw new ValidationException("La réinitialisation est désactivée par la configuration.");
        Set<ResetModule> affected = expand(request.modules());
        Map<String, String> blocked = blockedReasons(affected);
        if (!blocked.isEmpty()) throw new ValidationException(String.join(" ", blocked.values()));
        String expectedPhrase = phrase(affected);
        if (!expectedPhrase.equals(request.confirmation()))
            throw new ValidationException("La phrase de confirmation ne correspond pas aux modules concernés.", "confirmation");

        Mode mode = request.mode();
        LocalDate beforeDate = mode == Mode.BEFORE_DATE ? effectiveDate(request.beforeDate()) : null;
        List<String> photoTypes = photoTypes(request.modules());
        Map<String, Long> deleted = new LinkedHashMap<>();
        List<TableRule> selected = selectedTables(affected, mode, beforeDate);
        lockTargets(selected, photoTypes);

        // Cloudinary est vidé en dernier (après le commit SQL) ; on ne mémorise ici que les identifiants.
        List<String> cloudinaryAssets = photoTypes.isEmpty() ? List.of() : collectCloudinaryAssets(photoTypes, beforeDate);
        if (!photoTypes.isEmpty()) {
            deletePhotoRows(photoTypes, beforeDate, deleted);
        }

        if (mode == Mode.BEFORE_DATE) {
            // DELETE : les tables enfants doivent être vidées avant leurs parents.
            for (TableRule table : foreignKeyDeleteOrder(selected)) deleted.put(table.name(), deleteTable(table, mode, beforeDate));
        } else {
            // TRUNCATE d'un seul bloc : PostgreSQL gère lui-même les clés étrangères entre les tables listées.
            for (TableRule table : selected) deleted.put(table.name(), countTable(table, mode, beforeDate));
            String truncateList = selected.stream().map(table -> "public." + table.name()).collect(Collectors.joining(", "));
            if (!truncateList.isBlank()) jdbc.execute("TRUNCATE TABLE " + truncateList + " RESTART IDENTITY");
        }

        if (mode != Mode.BEFORE_DATE) {
            resetOwnedSequences(selected);
            resetCustomReferenceSequences(affected);
            if (!photoTypes.isEmpty()) resetSequence("photo", "id_photo");
            if (photoTypes.stream().anyMatch(CATALOG_PHOTO_TYPES::contains)) resetSequence("room_photo", "id_photo");
        }
        // « Réinitialiser » (et non « Vider ») restaure les données de référence du module, dans la même transaction.
        if (mode == Mode.RESET && affected.contains(ResetModule.CATALOG)) restoreCatalogSeed();
        if (request.modules().contains(ResetModule.CUSTOMER)) restoreWalkInCustomer();

        long actorId = jdbc.queryForObject("SELECT id_user FROM users WHERE username=?", Long.class, actor);
        Long auditId = jdbc.queryForObject("INSERT INTO data_reset_log(actor_user_id, modules, mode, before_date, deleted_rows) " +
                "VALUES (?, ?, ?, ?, ?::jsonb) RETURNING id_reset", Long.class,
                actorId, affected.stream().map(Enum::name).sorted().collect(Collectors.joining(",")), mode.name(), beforeDate,
                new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(deleted).toString());
        deleteCloudinaryAfterCommit(cloudinaryAssets);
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
            throw new ValidationException("Sélectionnez au moins un module et une opération.");
        if (mode == Mode.BEFORE_DATE && effectiveDate(date).isAfter(LocalDate.now()))
            throw new ValidationException("La date limite ne peut pas être dans le futur.", "beforeDate");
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
        if (!enabled) result.put("disabled", "La réinitialisation est désactivée côté serveur.");
        if (isProduction() && modules.contains(ResetModule.INVOICING))
            result.put("production-invoicing", "La facturation est interdite en production; les dépendances de cette sélection incluent la facturation.");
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

    /** Identifiants des images Cloudinary concernées ; à lire AVANT la suppression des lignes de photo. */
    private List<String> collectCloudinaryAssets(List<String> types, LocalDate date) {
        List<String> publicIds = new ArrayList<>();
        String predicate = "item_type IN ('" + String.join("','", types) + "')" + (date != null ? " AND created_at < ?" : "");
        Object[] args = date == null ? new Object[]{} : new Object[]{date};
        publicIds.addAll(jdbc.queryForList("SELECT public_id FROM public.photo WHERE " + predicate, String.class, args));
        if (types.stream().anyMatch(CATALOG_PHOTO_TYPES::contains))
            publicIds.addAll(jdbc.queryForList("SELECT public_id FROM public.room_photo WHERE " + datePredicate("created_at", date), String.class, args));
        return publicIds;
    }

    /**
     * Les fichiers Cloudinary ne sont supprimés qu'une fois la transaction SQL validée (audit compris) :
     * si elle échoue, aucune image n'est perdue. Une image qui ne peut pas être supprimée est seulement journalisée.
     */
    private void deleteCloudinaryAfterCommit(List<String> publicIds) {
        if (publicIds.isEmpty()) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { destroyCloudinaryAssets(publicIds); }
            });
        } else {
            destroyCloudinaryAssets(publicIds);
        }
    }

    private void destroyCloudinaryAssets(List<String> publicIds) {
        List<String> failed = new ArrayList<>();
        for (String publicId : publicIds) {
            try {
                Map<?, ?> response = cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "image", "invalidate", true));
                String status = (String) response.get("result");
                if (!"ok".equals(status) && !"not found".equals(status)) failed.add(publicId);
            } catch (Exception ex) {
                failed.add(publicId);
            }
        }
        if (!failed.isEmpty())
            log.warn("Réinitialisation terminée en base, mais {} image(s) Cloudinary n'ont pas pu être supprimées : {}", failed.size(), failed);
    }

    private void lockTargets(List<TableRule> tables, List<String> photoTypes) {
        Set<String> names = tables.stream().map(TableRule::name).collect(Collectors.toCollection(LinkedHashSet::new));
        if (!photoTypes.isEmpty()) names.add("photo");
        if (photoTypes.stream().anyMatch(CATALOG_PHOTO_TYPES::contains)) names.add("room_photo");
        if (names.isEmpty()) return;
        String targets = names.stream().sorted().map(name -> "public." + name).collect(Collectors.joining(", "));
        jdbc.execute("LOCK TABLE " + targets + " IN ACCESS EXCLUSIVE MODE");
    }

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

    /** Ordre de suppression (DELETE) : une table n'est supprimée qu'après toutes les tables qui la référencent. */
    private List<TableRule> foreignKeyDeleteOrder(List<TableRule> tables) {
        Set<String> names = tables.stream().map(TableRule::name).collect(Collectors.toSet());
        Map<String, Set<String>> parentsByChild = new HashMap<>();   // table -> tables qu'elle référence
        Map<String, Integer> pendingChildren = new HashMap<>();      // table -> tables qui la référencent et restent à vider
        names.forEach(name -> pendingChildren.put(name, 0));
        jdbc.query("SELECT child.relname, parent.relname FROM pg_constraint fk " +
                "JOIN pg_class child ON child.oid=fk.conrelid JOIN pg_namespace cn ON cn.oid=child.relnamespace " +
                "JOIN pg_class parent ON parent.oid=fk.confrelid JOIN pg_namespace pn ON pn.oid=parent.relnamespace " +
                "WHERE fk.contype='f' AND cn.nspname='public' AND pn.nspname='public'",
                rs -> {
                    String child = rs.getString(1), parent = rs.getString(2);
                    if (names.contains(child) && names.contains(parent) && !child.equals(parent)
                            && parentsByChild.computeIfAbsent(child, ignored -> new HashSet<>()).add(parent))
                        pendingChildren.merge(parent, 1, Integer::sum);
                });
        ArrayDeque<String> ready = new ArrayDeque<>(names.stream().filter(name -> pendingChildren.get(name) == 0).sorted().toList());
        List<String> order = new ArrayList<>();
        while (!ready.isEmpty()) {
            String table = ready.removeFirst();
            order.add(table);
            for (String parent : parentsByChild.getOrDefault(table, Set.of()).stream().sorted().toList()) {
                if (pendingChildren.merge(parent, -1, Integer::sum) == 0) ready.addLast(parent);
            }
        }
        if (order.size() != names.size()) {
            Set<String> remaining = new java.util.TreeSet<>(names);
            remaining.removeAll(order);
            throw new IllegalStateException("Dépendance cyclique entre tables de réinitialisation : " + remaining);
        }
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

    private void restoreCatalogSeed() {
        // Exécuté sur la connexion de la transaction en cours : en cas d'erreur, toute la réinitialisation est annulée.
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection,
                    new EncodedResource(new ClassPathResource(CATALOG_SEED_SCRIPT), StandardCharsets.UTF_8));
            return null;
        });
    }

    private void restoreWalkInCustomer() {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM customer WHERE id_customer=?", Integer.class, walkInCustomerId);
        if (exists != null && exists > 0) return;
        // Même identité que le script d'initialisation (Init.sql) ; firstname est obligatoire.
        jdbc.update("INSERT INTO customer(id_customer, lastname, firstname) OVERRIDING SYSTEM VALUE VALUES (?, 'Client', 'de passage')", walkInCustomerId);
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
        for (ResetModule module : modules) {
            for (String sequence : REFERENCE_SEQUENCES.getOrDefault(module, List.of())) restart(sequence);
        }
    }

    private void restart(String sequence) {
        // Une séquence absente de la base ne doit pas faire échouer toute la réinitialisation.
        if (jdbc.queryForObject("SELECT to_regclass(?)", String.class, "public." + sequence) == null) {
            log.warn("Séquence {} introuvable : non réinitialisée.", sequence);
            return;
        }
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

