package com.freshbulk.scheduler;

import com.freshbulk.entity.BusinessSettings;
import com.freshbulk.entity.CustomerLedgerEntry;
import com.freshbulk.entity.PaymentDueReminder;
import com.freshbulk.enums.CustomerLedgerEntryType;
import com.freshbulk.enums.EmailType;
import com.freshbulk.enums.NotificationType;
import com.freshbulk.repository.CustomerLedgerEntryRepository;
import com.freshbulk.repository.PaymentDueReminderRepository;
import com.freshbulk.service.BusinessSettingsService;
import com.freshbulk.service.CustomerLedgerService;
import com.freshbulk.service.EmailNotificationService;
import com.freshbulk.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Scheduled credit payment reminder processor preventing duplicate reminder emails per day.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentDueReminderScheduler {

    private final CustomerLedgerEntryRepository ledgerRepository;
    private final CustomerLedgerService customerLedgerService;
    private final PaymentDueReminderRepository reminderRepository;
    private final BusinessSettingsService settingsService;
    private final NotificationService notificationService;
    private final EmailNotificationService emailNotificationService;

    @Scheduled(cron = "${app.erp.reminder-cron:0 0 8 * * *}", zone = "Asia/Kolkata")
    @Transactional
    public void processPaymentDueReminders() {
        BusinessSettings settings = settingsService.getOrInitializeSettings();
        LocalDate today = LocalDate.now(settingsService.getConfiguredZone());
        LocalDate upcomingHorizon = today.plusDays(settings.getCreditReminderDaysBefore());

        List<CustomerLedgerEntry> entries = ledgerRepository.findAll();
        for (CustomerLedgerEntry entry : entries) {
            if (entry.getDueDate() == null || entry.getEntryType() != CustomerLedgerEntryType.CREDIT_SALE) {
                continue;
            }
            BigDecimal outstanding = customerLedgerService.getOutstandingBalance(entry.getCustomer().getId());
            if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            boolean overdue = entry.getDueDate().isBefore(today);
            boolean upcoming = !overdue && !entry.getDueDate().isAfter(upcomingHorizon);
            if (!overdue && !upcoming) {
                continue;
            }

            String kind = overdue ? "OVERDUE" : "UPCOMING";
            if (reminderRepository.existsByPartyTypeAndReferenceIdAndReminderKindAndReminderDate(
                    "CUSTOMER", entry.getId(), kind, today)) {
                continue;
            }

            PaymentDueReminder rec = new PaymentDueReminder();
            rec.setPartyType("CUSTOMER");
            rec.setPartyId(entry.getCustomer().getId());
            rec.setReferenceType("CUSTOMER_LEDGER");
            rec.setReferenceId(entry.getId());
            rec.setReminderKind(kind);
            rec.setReminderDate(today);
            reminderRepository.save(rec);

            notificationService.notifyUser(
                    entry.getCustomer(),
                    overdue ? "Overdue Payment Reminder" : "Upcoming Payment Due",
                    "Reference " + entry.getEntryReference() + " (Due: " + entry.getDueDate() + ") · Outstanding balance: INR " + outstanding,
                    NotificationType.PAYMENT_UPDATE,
                    "CUSTOMER_LEDGER",
                    entry.getId()
            );

            emailNotificationService.queueErpNotification(
                    entry.getCustomer(),
                    overdue ? EmailType.PAYMENT_OVERDUE : EmailType.PAYMENT_DUE_REMINDER,
                    "DUE_REM_" + kind + "_" + entry.getId() + "_" + today,
                    "Arun Wholesale Mandi - " + (overdue ? "Overdue Payment Notice" : "Upcoming Payment Due Reminder"),
                    overdue
                            ? "Your wholesale credit balance is past due. Please arrange settlement at your earliest convenience."
                            : "This is a friendly reminder regarding an upcoming wholesale credit due date.",
                    entry.getEntryReference(),
                    kind,
                    "Due Date: " + entry.getDueDate() + " | Current Outstanding Balance: INR " + outstanding,
                    "/customer/payments"
            );
        }
    }
}
