package com.example.springdemo.service;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Readiness signal for IPFS. When IPFS_REQUIRED=true but no real IPFS API is
 * configured the indicator is DOWN (startup also fails fast in that case, so
 * this covers configuration drift after boot). In local stub mode it reports
 * UP with the mode spelled out, so stub operation is never silent.
 */
@Component
public class IpfsHealthIndicator implements HealthIndicator {

    private final IpfsService ipfsService;

    public IpfsHealthIndicator(IpfsService ipfsService) {
        this.ipfsService = ipfsService;
    }

    @Override
    public Health health() {
        if (ipfsService.isRealMode()) {
            return Health.up().withDetail("mode", "real").build();
        }
        if (ipfsService.isRequired()) {
            return Health.down()
                    .withDetail("mode", "stub")
                    .withDetail("error", "IPFS_REQUIRED=true but IPFS_API_URL is not configured")
                    .build();
        }
        return Health.up()
                .withDetail("mode", "stub")
                .withDetail("warning", "mock CIDs only; set IPFS_REQUIRED=true in production")
                .build();
    }
}
