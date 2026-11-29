package mg.lagrace.api.clientauth.dto;

public record ClientSessionResponse(Long customerId, String firstName, String lastName, String email) { }
