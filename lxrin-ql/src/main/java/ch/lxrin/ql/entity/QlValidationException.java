package ch.lxrin.ql.entity;

import ch.lxrin.ql.runtime.QlException;

/** An entity breaks a rule of its definition ({@code notNull}, {@code length}); thrown before any SQL is sent. */
public class QlValidationException extends QlException {

    private static final long serialVersionUID = 1L;

    /** Creates the exception with an SLF4J-style message. */
    public QlValidationException(String message, Object... args) {
        super(message, args);
    }
}
