package app.taza.analytics;

import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AnalyticsController {

    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/api/v1/analytics/overview")
    public AnalyticsService.Overview overview(@RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        return analytics.overview(from, to);
    }

    @GetMapping("/api/v1/analytics/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        return analytics.exportTransactions(from, to);
    }
}
