package com.gallop.fastddd.consumer.identity;

import com.example.project.web.OrderController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 回归（issue #9）：应用自己的接口在 {@code /api/**} 下时，要出现在 knife4j 的 business-api 分组里。
 *
 * <p>框架自带的认证接口也在 {@code /api/**} 下，不能混进来。场景自带的 {@code /api/probe/secured} 在
 * {@code com.gallop.fastddd.consumer.identity} 包下：以 {@code com.gallop.fastddd} 开头、但不是框架的模块包，
 * 不能因为按包排除框架接口而丢失；{@code /api/orders/{id}} 则和 {@code init-project} 生成的项目一样，
 * 在 {@code com.gallop.fastddd} 之外。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {IdentityDisabledConsumerTest.App.class, OrderController.class})
@AutoConfigureMockMvc
class BusinessApiGroupConsumerTest {

    /** 框架自带的认证接口，都在 {@code /api/**} 下。 */
    private static final List<String> AUTH_ENDPOINTS_OF_THE_FRAMEWORK = List.of(
            "/api/auth/code/send", "/api/auth/login", "/api/auth/logout", "/api/auth/refresh", "/api/auth/userinfo");

    /** 项目代码不在 {@code com.gallop.fastddd} 包下的接口。 */
    private static final String ENDPOINT_OUTSIDE_THE_FRAMEWORK_PACKAGE = "/api/orders/{id}";

    /** 项目代码在 {@code com.gallop.fastddd.<项目名>} 包下的接口。 */
    private static final String ENDPOINT_UNDER_THE_FRAMEWORK_PACKAGE_PREFIX = "/api/probe/secured";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void businessGroupShouldContainTheEndpointsOfTheApplicationOnly() throws Exception {
        Set<String> business = pathsOf("business-api");

        assertThat(business)
                .as("应用自己的接口在 /api/** 下，business-api 分组里必须能看到")
                .contains(ENDPOINT_OUTSIDE_THE_FRAMEWORK_PACKAGE, ENDPOINT_UNDER_THE_FRAMEWORK_PACKAGE_PREFIX);
        assertThat(business)
                .as("框架自带的认证接口也在 /api/** 下，不能混进 business-api")
                .doesNotContainAnyElementsOf(AUTH_ENDPOINTS_OF_THE_FRAMEWORK);
    }

    @Test
    void frameworkGroupShouldKeepScanningTheFrameworkPackage() throws Exception {
        Set<String> framework = pathsOf("fastddd-framework");

        assertThat(framework)
                .as("框架自带的认证接口属于 fastddd-framework 分组")
                .containsAll(AUTH_ENDPOINTS_OF_THE_FRAMEWORK);
        assertThat(framework)
                .as("不在 com.gallop.fastddd 包下的应用接口不属于 fastddd-framework 分组")
                .doesNotContain(ENDPOINT_OUTSIDE_THE_FRAMEWORK_PACKAGE);
    }

    /** 和 knife4j 页面一样，请求带分组名的地址，取出文档里的全部路径。 */
    private Set<String> pathsOf(String group) throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs/" + group))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode paths = new ObjectMapper().readTree(body).get("paths");
        assertThat(paths).as(group + " 分组的文档里应有 paths").isNotNull();
        Set<String> names = new TreeSet<>();
        paths.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
