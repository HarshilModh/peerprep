package com.peerprep.common.config;

import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

// [Spring] @EnableScheduling starts a single-threaded TaskScheduler that invokes @Scheduled
// methods. That covers ONE instance; with several API instances each has its own scheduler,
// so ShedLock adds a DB-backed mutex (the shedlock table): before running, an instance must
// grab the row for the job name — losers skip that run (invariant 4: no double-firing).
@Configuration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT30S")
public class SchedulingConfig {

  @Bean
  public LockProvider lockProvider(DataSource dataSource) {
    return new JdbcTemplateLockProvider(
        JdbcTemplateLockProvider.Configuration.builder()
            .withJdbcTemplate(new JdbcTemplate(dataSource))
            // Lock timestamps come from Postgres, not the app server — instances with
            // skewed clocks can't steal each other's locks.
            .usingDbTime()
            .build());
  }
}
