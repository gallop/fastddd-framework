package com.gallop.fastddd.monitor.sql;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 慢查询日志走单独的 {@code SLOW_QUERY} Logger 的回归测试。
 *
 * <p>ELK 模板（{@code logback-elk.xml}）把 {@code SLOW_QUERY} 这个 Logger 接到 {@code logs/slow-query.log}。
 * 以前慢查询和普通 SQL 一样从记录器自己的 Logger 输出，只进了 {@code logs/sql-monitoring.log}，
 * {@code logs/slow-query.log} 一直是空的。
 *
 * @author gallop
 * @since 2026-12-11
 */
class SqlMonitoringExecutionRecorderSlowQueryLogTest {

    private static final String SLOW_QUERY_LOGGER = "SLOW_QUERY";

    private final ListAppender<ILoggingEvent> slowQueryLog = new ListAppender<>();
    private final ListAppender<ILoggingEvent> recorderLog = new ListAppender<>();

    private SqlMonitoringExecutionRecorder recorder;

    @BeforeEach
    void setUp() {
        SqlMonitoringProperties properties = new SqlMonitoringProperties();
        properties.setEnabled(true);
        properties.setSlowQueryThreshold(1000L);
        recorder = new SqlMonitoringExecutionRecorder(
                new SqlMetricsCollector(new SimpleMeterRegistry(), properties), properties);
        slowQueryLog.start();
        recorderLog.start();
        ((Logger) LoggerFactory.getLogger(SLOW_QUERY_LOGGER)).addAppender(slowQueryLog);
        ((Logger) LoggerFactory.getLogger(SqlMonitoringExecutionRecorder.class)).addAppender(recorderLog);
    }

    @AfterEach
    void tearDown() {
        ((Logger) LoggerFactory.getLogger(SLOW_QUERY_LOGGER)).detachAppender(slowQueryLog);
        ((Logger) LoggerFactory.getLogger(SqlMonitoringExecutionRecorder.class)).detachAppender(recorderLog);
        slowQueryLog.stop();
        recorderLog.stop();
    }

    @Test
    void slowQueryIsLoggedByTheSlowQueryLoggerOnly() {
        recorder.record("SELECT COUNT(*) FROM t_order", 1500L, "jdbc:h2:mem:test", true, null, null);

        List<ILoggingEvent> events = slowQueryLog.list;
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getLevel()).isEqualTo(Level.WARN);
        assertThat(events.get(0).getFormattedMessage()).isEqualTo("Slow SQL detected: 1500ms");
        assertThat(recorderLog.list).isEmpty();
    }

    @Test
    void ordinaryExecutionIsLoggedByTheRecorderAndNotByTheSlowQueryLogger() {
        recorder.record("SELECT COUNT(*) FROM t_order", 12L, "jdbc:h2:mem:test", true, null, null);

        assertThat(recorderLog.list).hasSize(1);
        assertThat(recorderLog.list.get(0).getLevel()).isEqualTo(Level.INFO);
        assertThat(recorderLog.list.get(0).getFormattedMessage()).isEqualTo("SQL executed: 12ms");
        assertThat(slowQueryLog.list).isEmpty();
    }
}
