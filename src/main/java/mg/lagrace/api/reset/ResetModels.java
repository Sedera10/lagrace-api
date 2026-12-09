package mg.lagrace.api.reset;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ResetModels {
    private ResetModels() {}

    public enum Mode { CLEAR, RESET, BEFORE_DATE }
    public enum ResetModule { EMPLOYEE, CUSTOMER, CATALOG, BOOKINGS, INVOICING, PHOTOS, VISITS }

    public record PreviewRequest(Set<ResetModule> modules, Mode mode, LocalDate beforeDate) {}
    public record ExecuteRequest(Set<ResetModule> modules, Mode mode, LocalDate beforeDate, String confirmation) {}
    public record TableCount(String table, long rows, boolean dateFiltered) {}
    public record PreviewResponse(List<ResetModule> requestedModules, List<ResetModule> affectedModules,
            Mode mode, LocalDate beforeDate, String confirmationPhrase, boolean enabled,
            boolean allowedInEnvironment, List<TableCount> tables, Map<String, String> blockedReasons) {}
    public record ExecutionResponse(List<ResetModule> affectedModules, Mode mode, LocalDate beforeDate,
            Map<String, Long> deletedRows, long auditId, String completedAt) {}
}

