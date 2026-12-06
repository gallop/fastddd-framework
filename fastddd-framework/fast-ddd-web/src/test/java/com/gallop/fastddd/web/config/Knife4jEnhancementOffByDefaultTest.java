package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 规则 2：什么都不配置时增强是关的（默认行为不变），knife4j 页面按它自己的默认设置工作。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class)
@AutoConfigureMockMvc
class Knife4jEnhancementOffByDefaultTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    @Test
    void nothingShouldBeDerived() {
        assertThat(((ConfigurableEnvironment) environment).getPropertySources().stream().map(PropertySource::getName))
                .as("没有开关需要折算时，环境里不该多出任何属性")
                .noneMatch(ApiDocsSwitches.DERIVED_PROPERTY_SOURCE::equals);
    }

    @Test
    void theEnhancementShouldBeOff() {
        assertThat(environment.getProperty("knife4j.enable")).isNotEqualTo("true");
        assertThat(properties.isEnhance()).isFalse();
    }

    @Test
    void theDocumentsShouldCarryNoEnhancementSettings() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs").at("/x-openapi").isMissingNode()).isTrue();
    }
}
