package tech.kayys.numou.development.application.governance;

/**
 * Signals that another transaction has already claimed a tenant-scoped
 * idempotency key. The failed unit of work must be rolled back before lookup.
 */
public final class IdempotencyKeyAlreadyExistsException extends RuntimeException {
    public IdempotencyKeyAlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }
}
