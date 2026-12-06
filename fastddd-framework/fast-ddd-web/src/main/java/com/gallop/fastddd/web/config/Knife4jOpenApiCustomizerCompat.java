package com.gallop.fastddd.web.config;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jSetting;
import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import com.github.xiaoymin.knife4j.spring.extension.OpenApiExtensionResolver;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.models.OpenAPI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SpringDocConfigProperties.GroupConfig;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.RestController;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * knife4j 4.5.0 的 {@link Knife4jOpenApiCustomizer} 在 springdoc 2.8 下的等价实现。
 *
 * <p>knife4j 4.5.0 是按 springdoc 2.3 编译的，它的 {@code addOrderExtension} 把
 * {@code SpringDocConfigProperties.getGroupConfigs()} 链接成返回 {@code List} 的方法；FastDDD 用的 springdoc 2.8 里
 * 这个方法返回 {@code Set}，于是 knife4j 自己的实现在 springdoc 2.8 下只要运行就抛 {@code NoSuchMethodError}，
 * 文档地址都是 500。
 *
 * <p>本类的 {@link #customise} 按 knife4j 4.5.0 的字节码逐句重写（{@code x-setting}、{@code x-markdownFiles}、
 * tag 的 {@code x-order}）。和原实现有意不同的只有三处：{@code getGroupConfigs()} 改成按名字反射调用、
 * 按 {@code Collection} 接收，不依赖返回类型；扫描到的类改用 {@link ClassUtils#forName} 以默认类加载器加载，
 * 应用的控制器由别的类加载器加载时也找得到；调试日志和日志类别换成了本类的。
 *
 * <p>仍然继承 knife4j 的类，按类型查找这个 Bean 的代码不受影响。它用的两份配置沿用被替换的那个对象手里的，
 * 由 {@link Knife4jOpenApiCustomizerCompatPostProcessor} 从原对象里取出来传进来。
 * 和 knife4j 的原类一样不加 {@code final}：应用可以照旧继承它，AOP 也照旧能给它套代理。
 *
 * @author gallop
 * @since 2026-12-06
 */
public class Knife4jOpenApiCustomizerCompat extends Knife4jOpenApiCustomizer {

    private static final Logger log = LoggerFactory.getLogger(Knife4jOpenApiCustomizerCompat.class);

    private final Knife4jProperties knife4jProperties;

    private final SpringDocConfigProperties springDocConfigProperties;

    /**
     * {@code getGroupConfigs()}。springdoc 2.3 里返回 {@code List}，2.8 里返回 {@code Set}，
     * 所以按名字调用、不写死返回类型。
     */
    private final Method groupConfigs;

    public Knife4jOpenApiCustomizerCompat(Knife4jProperties knife4jProperties,
                                          SpringDocConfigProperties springDocConfigProperties) {
        super(knife4jProperties, springDocConfigProperties);
        // 父类把这两份配置放在包内可见的字段里，这里自己留一份
        this.knife4jProperties = knife4jProperties;
        this.springDocConfigProperties = springDocConfigProperties;
        this.groupConfigs = groupConfigsMethod();
    }

    @Override
    public void customise(OpenAPI openAPI) {
        log.debug("Knife4j OpenApiCustomizer (FastDDD implementation for springdoc 2.8)");
        if (knife4jProperties.isEnable()) {
            Knife4jSetting setting = knife4jProperties.getSetting();
            OpenApiExtensionResolver resolver = new OpenApiExtensionResolver(setting, knife4jProperties.getDocuments());
            resolver.start();
            Map<String, Object> extensions = new HashMap<>();
            extensions.put("x-setting", setting);
            extensions.put("x-markdownFiles", resolver.getMarkdownFiles());
            openAPI.addExtension("x-openapi", extensions);
        }
        addOrderExtension(openAPI);
    }

    private void addOrderExtension(OpenAPI openAPI) {
        Collection<GroupConfig> groupConfigs = groupConfigs();
        if (CollectionUtils.isEmpty(groupConfigs)) {
            return;
        }
        Set<String> packages = groupConfigs.stream()
                .map(GroupConfig::getPackagesToScan)
                .filter(packagesToScan -> !CollectionUtils.isEmpty(packagesToScan))
                .flatMap(Collection::stream)
                .collect(Collectors.toSet());
        if (CollectionUtils.isEmpty(packages)) {
            return;
        }
        Set<Class<?>> apiSupportClasses = packages.stream()
                .map(basePackage -> scanPackageByAnnotation(basePackage, RestController.class))
                .flatMap(Set::stream)
                .filter(controller -> controller.isAnnotationPresent(ApiSupport.class))
                .collect(Collectors.toSet());
        if (apiSupportClasses.isEmpty()) {
            return;
        }
        Map<String, Integer> tagOrder = new HashMap<>();
        apiSupportClasses.forEach(controller -> {
            Tag tag = getTag(controller);
            if (tag != null) {
                tagOrder.putIfAbsent(tag.name(), controller.getAnnotation(ApiSupport.class).order());
            }
        });
        if (openAPI.getTags() == null) {
            return;
        }
        openAPI.getTags().forEach(tag -> {
            if (tagOrder.containsKey(tag.getName())) {
                tag.addExtension("x-order", tagOrder.get(tag.getName()));
            }
        });
    }

    /**
     * 反射调用 {@code getGroupConfigs()}。写死成 {@code Set} 的话，在 knife4j 4.5.0 自己能正常工作的 springdoc 2.3 上
     * 反而会抛 {@code NoSuchMethodError}。
     */
    @SuppressWarnings("unchecked")
    private Collection<GroupConfig> groupConfigs() {
        try {
            return (Collection<GroupConfig>) groupConfigs.invoke(springDocConfigProperties);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read the springdoc group configs", e);
        }
    }

    private static Method groupConfigsMethod() {
        try {
            return SpringDocConfigProperties.class.getMethod("getGroupConfigs");
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("SpringDocConfigProperties.getGroupConfigs() does not exist: the springdoc"
                    + " version on the classpath is not supported by FastDDD's knife4j compatibility layer", e);
        }
    }

    /** {@code @Tag} 写在类上就用类上的，否则依次找接口上的。 */
    private static Tag getTag(Class<?> controller) {
        Tag tag = controller.getAnnotation(Tag.class);
        if (tag == null) {
            for (Class<?> iface : controller.getInterfaces()) {
                tag = iface.getAnnotation(Tag.class);
                if (tag != null) {
                    break;
                }
            }
        }
        return tag;
    }

    private static Set<Class<?>> scanPackageByAnnotation(String basePackage, Class<? extends Annotation> annotation) {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(annotation));
        Set<Class<?>> classes = new HashSet<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(basePackage)) {
            try {
                // 用线程上下文的类加载器，而不是本类所在的那个：应用自己的控制器可能由另一个类加载器加载
                // （例如 spring-boot-devtools 的 RestartClassLoader），从 jar 包里直接 Class.forName 是看不到的
                classes.add(ClassUtils.forName(candidate.getBeanClassName(), ClassUtils.getDefaultClassLoader()));
            } catch (ClassNotFoundException e) {
                // 和 knife4j 4.5.0 一致：加载不了的类跳过
            }
        }
        return classes;
    }
}
