package tn.pfa.smart_reclamation.ai;

public class AiFailure extends RuntimeException {
    public enum Code { UNAVAILABLE, TIMEOUT, INVALID_RESPONSE, DISABLED, INTERRUPTED }
    private final Code code;
    public AiFailure(Code code) {
        super(code.name());
        this.code = code;
    }
    public Code code() { return code; }
}
