package com.gallop.fastddd.security.config;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 集成指南 3.2 节的 {@code permit-all-paths} 示例必须列出默认白名单的全部路径，顺序也与默认值一致。
 *
 * <p>这个列表是整体替换：示例里少写一条，照着抄的项目就有一条路径被拦住。新增默认路径时，示例要同步。
 *
 * <p>测试运行在模块目录下，所以文档的相对路径是 {@code ../../docs/security/INTEGRATION_GUIDE.md}。
 * 模块被单独拷出去构建、旁边没有仓库根目录时跳过；在仓库里而文档读不到时直接失败。
 */
class IntegrationGuideWhitelistExampleTest {

    private static final Path REPOSITORY_ROOT = Path.of("..", "..");
    private static final Path GUIDE = REPOSITORY_ROOT.resolve("docs").resolve("security").resolve("INTEGRATION_GUIDE.md");

    @Test
    void whitelistExampleShouldListEveryDefaultPathInTheDefaultOrder() throws IOException {
        if (!Files.exists(REPOSITORY_ROOT.resolve("pom.xml"))) {
            Assumptions.assumeTrue(Files.exists(GUIDE), "模块目录下没有仓库，跳过: " + GUIDE.toAbsolutePath());
        }

        List<String> defaults = new SecurityHttpProperties().getPermitAllPaths();
        List<String> example = pathsOfWhitelistExample(Files.readString(GUIDE));

        // 示例在默认路径之外还可以带自己的业务路径（例如 /ws/**）；默认路径本身要都在，且先后顺序不变
        assertThat(example.stream().filter(defaults::contains).toList())
                .as("集成指南 3.2 节的示例要按默认顺序列出默认白名单的全部路径")
                .isEqualTo(defaults);
    }

    /** 取 3.2 节第一个 yaml 代码块里 {@code permit-all-paths:} 下面的列表项（去掉行尾注释）。 */
    private static List<String> pathsOfWhitelistExample(String guide) {
        int section = guide.indexOf("### 3.2 放行路径配置");
        assertThat(section).as("集成指南里应有 3.2 节").isNotNegative();
        int blockStart = guide.indexOf("```yaml", section);
        int listStart = guide.indexOf("permit-all-paths:", blockStart);
        int blockEnd = guide.indexOf("```", listStart);
        assertThat(blockStart).as("3.2 节应有 yaml 代码块").isGreaterThan(section);
        assertThat(listStart).as("3.2 节的代码块里应有 permit-all-paths").isGreaterThan(blockStart);
        assertThat(blockEnd).as("代码块应结束").isGreaterThan(listStart);
        return guide.substring(listStart, blockEnd).lines()
                .map(String::trim)
                .filter(line -> line.startsWith("- "))
                .map(line -> line.substring(2).replaceAll("\\s+#.*$", "").trim())
                .toList();
    }
}
