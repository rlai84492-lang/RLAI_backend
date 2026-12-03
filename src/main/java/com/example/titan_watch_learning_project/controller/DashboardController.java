
package com.example.titan_watch_learning_project.controller;

import com.example.titan_watch_learning_project.dto.DashboardResponse;
import com.example.titan_watch_learning_project.entity.Lead;
import com.example.titan_watch_learning_project.repository.DashboardDataRepository;
import com.example.titan_watch_learning_project.service.DashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;


@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DashboardController {

    /** Single service dependency — no repository injected here. */
    private final DashboardService dashboardService;

    private final DashboardDataRepository repo;



    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN','STORE_MANAGER')")
    public ResponseEntity<DashboardResponse> getDashboard(
            @RequestParam(defaultValue = "bday_t10") String flow,
            @RequestParam(defaultValue = "today")    String range,
            @RequestParam(required = false)          String startDate,
            @RequestParam(required = false)          String endDate
    ) {
        DashboardResponse response = dashboardService.getDashboardDataByFlow(
                flow, range, startDate, endDate);

        // Allow CDN / browser to cache for 30s — reduces repeated API hits
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(30, TimeUnit.SECONDS).mustRevalidate())
                .body(response);
    }


    @GetMapping("/dashboard/counts")
    @PreAuthorize("hasAnyRole('ADMIN','STORE_MANAGER')")
    public ResponseEntity<Map<String, Long>> getCounts() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(30, TimeUnit.SECONDS))
                .body(dashboardService.getFlowCounts());
    }


    @GetMapping("/bot-sessions")
    @PreAuthorize("hasAnyRole('ADMIN','STORE_MANAGER')")
    public ResponseEntity<Map<String, Object>> getSessions(
            @RequestParam(defaultValue = "bday_t10")     String flow,
            @RequestParam(defaultValue = "today")        String range,
            @RequestParam(required = false)              String startDate,
            @RequestParam(required = false)              String endDate,
            @RequestParam(required = false)              String collection,
            @RequestParam(required = false)              String brand,
            @RequestParam(required = false)              String step,
            @RequestParam(required = false)              String search,
            @RequestParam(defaultValue = "lastActivity") String sortField,
            @RequestParam(defaultValue = "desc")         String sortDir,
            @RequestParam(defaultValue = "0")            int    page,
            @RequestParam(defaultValue = "100")          int    size
    ) {
        // HTTP-level cap: prevent someone passing size=999999 and causing timeouts.
        // ServiceImpl also enforces its own cap of 500 — belt and suspenders.
        int safeSize = Math.min(Math.max(size, 1), 500);

        Map<String, Object> result = dashboardService.getSessionsPaginated(
                flow, range, startDate, endDate,
                collection, brand, step, search,
                sortField, sortDir,
                Math.max(page, 0), safeSize);

        // Sessions are live data — do not cache
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    /**
     * GET /api/bot-sessions/flow/{flow}
     * Legacy endpoint — still supported. Returns enriched session list filtered by flow.
     */
    @GetMapping("/bot-sessions/flow/{flow}")
    @PreAuthorize("hasAnyRole('ADMIN','STORE_MANAGER')")
    public List<DashboardResponse.SessionDto> getSessionsByFlow(@PathVariable String flow) {
        return dashboardService.getSessions()
                .stream()
                .filter(s -> flow.equalsIgnoreCase(s.getFlow()))
                .toList();
    }

    // ── Leads — Paginated ─────────────────────────────────────────────

    @GetMapping("/leads")
    @PreAuthorize("hasAnyRole('ADMIN','STORE_MANAGER')")
    public ResponseEntity<Map<String, Object>> getLeads(
            @RequestParam(defaultValue = "0")       int    page,
            @RequestParam(defaultValue = "100")     int    size,
            @RequestParam(required = false)         String flow,
            @RequestParam(defaultValue = "today")   String range,
            @RequestParam(required = false)         String startDate,
            @RequestParam(required = false)         String endDate
    ) {
        // Hard-cap to 200 — prevents OOM from large page requests
        int safeSize = Math.min(Math.max(size, 1), 200);

//        Pageable pageable = PageRequest.of(page, safeSize,
//                Sort.by("createdAt").descending());
        // ✅ Sort hata do — repository SQL mein already ORDER BY created_at DESC hai
        Pageable pageable = PageRequest.of(page, safeSize);

        Page<Lead> leadsPage = dashboardService.getLeadsPage(
                flow, range, startDate, endDate, pageable);


        Map<String, Long> leadMetrics = dashboardService.getLeadMetrics(
                flow, range, startDate, endDate);

        System.out.println(leadMetrics + "Leads Metrixs");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("leads",       leadsPage.getContent().stream()
                .map(dashboardService::toLeadDto).toList());
        body.put("totalLeads",  leadsPage.getTotalElements());
        body.put("totalPages",  leadsPage.getTotalPages());
        body.put("currentPage", page);
        body.put("pageSize",    safeSize);
        body.put("leadMetrics", leadMetrics);

        return ResponseEntity.ok(body);
    }

}
