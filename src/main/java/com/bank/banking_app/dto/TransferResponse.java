package com.bank.banking_app.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TransferResponse {

    private Long transactionId;
    private String referenceNumber;
    private Long senderAccountId;
    private String receiverAccountNumber;
    private String status;
    private BigDecimal amount;
    private BigDecimal senderBalance;
    private BigDecimal receiverBalance;
    private String transactionType;
    private LocalDateTime createdAt;
    private String message;
    private String reason;

    // JavaBean constructor for replaying stored JSON with Jackson.
    public TransferResponse() {}

    public TransferResponse(
            Long transactionId,
            String referenceNumber,
            String status,
            BigDecimal amount,
            BigDecimal senderBalance,
            BigDecimal receiverBalance,
            String message) {
        this.transactionId = transactionId;
        this.referenceNumber = referenceNumber;
        this.status = status;
        this.amount = amount;
        this.senderBalance = senderBalance;
        this.receiverBalance = receiverBalance;
        this.message = message;
    }

    public TransferResponse(
            Long transactionId,
            String referenceNumber,
            Long senderAccountId,
            String receiverAccountNumber,
            BigDecimal amount,
            BigDecimal senderBalance,
            String transactionType,
            String status,
            LocalDateTime createdAt,
            String message) {
        this.transactionId = transactionId;
        this.referenceNumber = referenceNumber;
        this.senderAccountId = senderAccountId;
        this.receiverAccountNumber = receiverAccountNumber;
        this.amount = amount;
        this.senderBalance = senderBalance;
        this.transactionType = transactionType;
        this.status = status;
        this.createdAt = createdAt;
        this.message = message;
    }

    // Standard JavaBean getters/setters for JSON serialization and replay.
    public Long getTransactionId() { return transactionId; }
    public void setTransactionId(Long transactionId) { this.transactionId = transactionId; }

    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }

    public Long getSenderAccountId() { return senderAccountId; }
    public void setSenderAccountId(Long senderAccountId) { this.senderAccountId = senderAccountId; }

    public String getReceiverAccountNumber() { return receiverAccountNumber; }
    public void setReceiverAccountNumber(String receiverAccountNumber) { this.receiverAccountNumber = receiverAccountNumber; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public BigDecimal getSenderBalance() { return senderBalance; }
    public void setSenderBalance(BigDecimal senderBalance) { this.senderBalance = senderBalance; }

    public BigDecimal getReceiverBalance() { return receiverBalance; }
    public void setReceiverBalance(BigDecimal receiverBalance) { this.receiverBalance = receiverBalance; }

    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    // Keep all record-style accessors for existing callers.
    public Long transactionId() { return transactionId; }
    public String referenceNumber() { return referenceNumber; }
    public Long senderAccountId() { return senderAccountId; }
    public String receiverAccountNumber() { return receiverAccountNumber; }
    public String status() { return status; }
    public BigDecimal amount() { return amount; }
    public BigDecimal senderBalance() { return senderBalance; }
    public BigDecimal receiverBalance() { return receiverBalance; }
    public String transactionType() { return transactionType; }
    public LocalDateTime createdAt() { return createdAt; }
    public String message() { return message; }
    public String reason() { return reason; }
}
