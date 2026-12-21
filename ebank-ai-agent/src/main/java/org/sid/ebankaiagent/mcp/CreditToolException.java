package org.sid.ebankaiagent.mcp;

// Refus métier renvoyé par credit-service : son message peut être montré au client
public class CreditToolException extends RuntimeException {
    public CreditToolException(String message) {
        super(message);
    }
}
