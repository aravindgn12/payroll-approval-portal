package com.payrollbackend.service;

import com.payrollbackend.dto.US3_PayrollBatchGridDTO;
import com.payrollbackend.model.Account;
import com.payrollbackend.model.PayrollBatch;
import com.payrollbackend.model.PayrollBatchPayment;
import com.payrollbackend.repository.US7_AccountRepository;
import com.payrollbackend.repository.PayrollBatchRepository;
import com.payrollbackend.repository.PayrollBatchPaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * USER STORY 3: PAYROLL CREATION & UPLOAD
 * Service for creating batches, managing payments, and file uploads
 */
@Service
public class US3_PayrollCreationService {

    private final PayrollBatchRepository batchRepo;
    private final PayrollBatchPaymentRepository paymentRepo;
    private final US7_AccountRepository accountRepository;

    @Autowired
    public US3_PayrollCreationService(PayrollBatchRepository batchRepo, 
                                      PayrollBatchPaymentRepository paymentRepo, 
                                      US7_AccountRepository accountRepository) {
        this.batchRepo = batchRepo;
        this.paymentRepo = paymentRepo;
        this.accountRepository = accountRepository;
    }

    // Save a batch (with payments)
    @Transactional
    public PayrollBatch saveBatch(PayrollBatch batch) {
        if (batch.getId() != null || batch.getPayments() == null || batch.getPayments().isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Expected a new batch with payments");
        }
        batch.setCreatedBy(org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication().getName());
        batch.setStatus("PENDING");
        batch.setCreatedAt(LocalDateTime.now());

        // Resolve debitAccount by ID if provided
        if (batch.getDebitAccount() != null && batch.getDebitAccount().getId() != null) {
            Account account = accountRepository.findById(batch.getDebitAccount().getId())
                    .orElseThrow(() -> new RuntimeException("Invalid debit account ID: " + batch.getDebitAccount().getId()));
            batch.setDebitAccount(account);
        } else {
            throw new RuntimeException("Debit account must be provided");
        }

        batch.setCurrency(batch.getDebitAccount().getCurrency());
        for (PayrollBatchPayment payment : batch.getPayments()) {
            if (payment.getId() != null) invalidPayment();
            payment.setBatch(batch);
        }
        recalculate(batch, batch.getPayments());
        return batchRepo.save(batch);
    }

    private void invalidPayment() {
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid payment amount, ID or currency");
    }

    private void recalculate(PayrollBatch batch, List<PayrollBatchPayment> payments) {
        double sum = 0, max = 0;
        for (var payment : payments) {
            Double amount = payment.getSalaryAmount();
            if (amount == null || !Double.isFinite(amount) || amount <= 0 ||
                    !batch.getCurrency().equals(payment.getCurrency())) invalidPayment();
            sum += amount;
            max = Math.max(max, amount);
        }
        if (!Double.isFinite(sum)) invalidPayment();
        batch.setTotalDebitAmount(sum);
        batch.setMaxDebitAmount(max);
        batch.setApproverUsers("");
        // Compute required approvers based on total amount and currency (INR thresholds)
        String curr = (batch.getCurrency() != null ? batch.getCurrency() : 
                      (batch.getDebitAccount() != null && batch.getDebitAccount().getCurrency() != null ? 
                       batch.getDebitAccount().getCurrency() : "INR")).toUpperCase();
        double total = batch.getTotalDebitAmount() != null ? batch.getTotalDebitAmount() : 0.0;
        double inrPer = switch (curr) {
            case "USD" -> 83.0;
            case "EUR" -> 90.0;
            default -> 1.0;
        };
        double t1 = 1_000_000.0 / inrPer;
        double t2 = 2_500_000.0 / inrPer;
        int req = 1;
        if (total > t1 && total < t2) req = 2; 
        else if (total >= t2) req = 3;
        batch.setRequiredApprovers(req);
        batch.setApprovalsDone(0);
    }

    public void requireEditable(PayrollBatch batch) {
        if (!"PENDING".equals(batch.getStatus()) || batch.getApprovalsDone() > 0) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "Batch is already under review");
        }
    }

    // Delete a batch by reference number
    @Transactional
    public boolean deleteBatch(String batchRefNo) {
        PayrollBatch existing = batchRepo.findByBatchReference(batchRefNo);
        if (existing == null) return false;
        requireEditable(existing);
        batchRepo.delete(existing);
        return true;
    }

    // Update a batch by reference number
    @Transactional
    public Optional<PayrollBatch> updateBatch(String batchRefNo, PayrollBatch payload) {
        PayrollBatch existing = batchRepo.findByBatchReference(batchRefNo);
        if (existing == null) return Optional.empty();

        requireEditable(existing);
        // Update debit account if provided
        if (payload.getDebitAccount() != null) {
            Account in = payload.getDebitAccount();
            if (in.getId() != null) {
                accountRepository.findById(in.getId()).ifPresent(existing::setDebitAccount);
            }
        }

        existing.setCurrency(existing.getDebitAccount().getCurrency());
        recalculate(existing, existing.getPayments());
        return Optional.of(batchRepo.save(existing));
    }

    // Get batch grid list for display
    public List<US3_PayrollBatchGridDTO> getBatchGridList() {
        return batchRepo.findAll().stream()
                .map(batch -> new US3_PayrollBatchGridDTO(
                        batch.getBatchReference(),
                        batch.getCreatedBy(),
                        batch.getCreatedAt(),
                        batch.getPayments() != null ? batch.getPayments().size() : 0,
                        batch.getMaxDebitAmount(),
                        batch.getTotalDebitAmount(),
                        batch.getStatus(),
                        batch.getCurrency(),
                        batch.getDebitAccount() != null ? batch.getDebitAccount().getNumber() : null)
                )
                .collect(Collectors.toList());
    }

    // Recompute and persist aggregate amounts for a batch from its payments
    @Transactional
    public void recomputeBatchAggregates(PayrollBatch batch) {
        if (batch == null) return;
        String reference = batch.getBatchReference();
        List<PayrollBatchPayment> payments = paymentRepo.findByBatch_BatchReference(reference);
        if (payments.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "Delete the batch instead of its last payment");
        }
        recalculate(batch, payments);
        batchRepo.save(batch);
    }
}
