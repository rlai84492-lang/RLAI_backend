
package com.example.titan_watch_learning_project.report;

//import com.example.titan_watch_learning_project.model.Lead;
import com.example.titan_watch_learning_project.entity.Lead;
import com.example.titan_watch_learning_project.repository.LeadRepository;
import com.example.titan_watch_learning_project.serviceImpl.EmailService;
import com.example.titan_watch_learning_project.serviceImpl.LeadExcelReportService;
import com.example.titan_watch_learning_project.util.AppTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class DailyLeadReportScheduler {

    private final LeadRepository leadRepository;
    private final EmailService emailService;
    private final LeadExcelReportService excelReportService;

    @Value("${report.email.recipients:}")
    private String recipients;

    @Value("${report.email.enabled:false}")
    private boolean reportEnabled;

    private static final String ALERT_RECIPIENTS =
            "niraj.singh@rightleft.ai,subramaniam.mani@rightleft.ai,samarthdevli55@gmail.com";

//    private static final String ALERT_RECIPIENTS = "samarthdevli55@gmail.com";

    @Scheduled(cron = "${report.email.cron:0 0 17 * * *}")
    public void sendDailyLeadReport() {

        if (!reportEnabled) {
            log.warn("Daily lead report is disabled. Skipping.");
            return;
        }

        if (recipients == null || recipients.isBlank()) {
            log.warn("Daily lead report recipients not configured. Skipping.");
            return;
        }

        try {
            log.info("Daily lead report job started...");

            // ✅ PRODUCTION — today's leads only
//            LocalDateTime startOfDay = AppTime.today().atStartOfDay();
            // ✅ CORRECT — kal ka poora din (midnight to midnight)
            LocalDateTime startOfDay = AppTime.today().minusDays(1).atStartOfDay(); // 16 July 00:00
            LocalDateTime endOfDay   = AppTime.today().atStartOfDay();               // 17 July 00:00

            // ❌ TESTING ONLY — uncomment to test with past data
//             LocalDateTime startOfDay = LocalDate.now().minusDays(7).atStartOfDay();



//            boolean testFailureMode = true; // ← Change to false for production
//
//            if (testFailureMode) {
//                throw new RuntimeException("TEST FAILURE — 1=0 condition triggered");
//            }

//            LocalDateTime endOfDay = AppTime.now();

//            List<Lead> todaysLeads = leadRepository.findByCreatedAtBetween(startOfDay, endOfDay);
            List<Lead> rawLeads = leadRepository.findByCreatedAtBetween(startOfDay, endOfDay);


            // Deduplicate: same phone + same leadType = ek hi lead
            Map<String, Lead> seen = new java.util.LinkedHashMap<>();
            for (Lead lead : rawLeads) {
                String key = lead.getPhone() + "_" + lead.getLeadType();
                seen.putIfAbsent(key, lead);  // pehli wali rakhta hai, baad wali skip
            }
            List<Lead> todaysLeads = new java.util.ArrayList<>(seen.values());


            if (todaysLeads.isEmpty()) {
                log.info("No leads found for today. Skipping email.");
                return;
            }

            String sheetTitle = "Daily Leads — " +  AppTime.today();
            String subject    = "Titan World — Daily Lead Report (" + AppTime.today() + ") — "
                    + todaysLeads.size() + " leads";
//            String emailBody  = emailService.buildDailyReportEmailBody(
//                    todaysLeads.size(), 0, 0);


            long callbacks = todaysLeads.stream()
                    .filter(l -> Lead.LeadType.CALLBACK.equals(l.getLeadType()))
                    .count();
            long storeVisits = todaysLeads.stream()
                    .filter(l -> Lead.LeadType.STORE_VISIT.equals(l.getLeadType()))
                    .count();

            String emailBody = emailService.buildDailyReportEmailBody(
                    todaysLeads.size(), (int) callbacks, (int) storeVisits);


            String fileName   = "leads_" + AppTime.today()  + ".xlsx";

            byte[] excelBytes = excelReportService.generateExcel(todaysLeads, sheetTitle);

            // Send report to customers
            emailService.sendEmailWithExcelAttachment(
                    recipients, subject, emailBody, excelBytes, fileName);

            log.info("Daily lead report sent successfully. totalLeads={} recipients={}",
                    todaysLeads.size(), recipients);

            // ✅ SUCCESS ALERT — Niraj + Subbu ko
            emailService.sendEmailWithExcelAttachment(
                    ALERT_RECIPIENTS,
                    "✅ Batch SUCCESS — Daily Lead Report " + AppTime.today(),
                    emailService.buildSuccessAlertBody(todaysLeads.size(), recipients),
                    new byte[0],
                    ""
            );
            log.info("Success alert sent to internal team.");

        } catch (Exception e) {
            log.error("Daily lead report job FAILED", e);

            // ❌ FAILURE ALERT — Niraj + Subbu ko
            try {
                emailService.sendEmailWithExcelAttachment(
                        ALERT_RECIPIENTS,
                        "❌ ALERT: Batch FAILED — Daily Lead Report " + AppTime.today(),
                        emailService.buildFailureAlertBody(e.getMessage()),
                        new byte[0],
                        ""
                );
                log.info("Failure alert sent to internal team.");
            } catch (Exception alertEx) {
                log.error("Failed to send failure alert", alertEx);
            }
        }
    }
}