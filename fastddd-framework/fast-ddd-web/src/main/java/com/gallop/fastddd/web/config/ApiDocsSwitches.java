package com.gallop.fastddd.web.config;

import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationProperty;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.context.properties.source.ConfigurationPropertySource;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.origin.PropertySourceOrigin;
import org.springframework.core.env.AbstractEnvironment;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.convert.ConversionException;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * 接口文档和 knife4j 的开关：解析结果，以及解析本身。
 *
 * <p>框架属性和底层库的原生属性是同一个设置的两个名字，这里把它们折算成一个结果：
 * <ol>
 *   <li>规则 1：同一个设置只认一处。只写了一处就用它；两处都写且值相同，没有问题；两处都写且值不同，
 *       启动失败，提示里写出这两个 key。不悄悄取其中一个。</li>
 *   <li>规则 2：生产屏蔽、Basic 认证、界面设置都是增强功能，配了任何一项就自动打开增强；同时又显式把增强
 *       关了，或者类路径上没有 knife4j，启动失败。什么都不配时增强是关的。</li>
 *   <li>规则 3：Basic 认证开了必须有用户名和密码，否则启动失败。</li>
 *   <li>规则 4：接口文档关着时，其余的都关：swagger-ui、增强、生产屏蔽、Basic 认证和界面设置都依赖接口文档。
 *       配置了就在启动日志里警告，写明哪些配置不起作用；两边写成不同的值、值写错了，照样报出来。</li>
 * </ol>
 *
 * <p>{@link #derived()} 是要补进环境的属性（使用者没写的那一边），{@link #enforced()} 是必须压过使用者
 * 显式配置的属性（接口文档关着时 swagger-ui 和 knife4j 的增强不能启动，它们依赖 springdoc 的配置类和属性 Bean；
 * knife4j 绑不上的语言写法折算成它绑得上的），{@link #problems()} 非空时应用不启动，{@link #warnings()} 是
 * 配置有问题但不致命的地方。
 *
 * <p>解析只读使用者的配置，读法和 Spring Boot 绑定 knife4j、springdoc 的配置时一样：框架装进环境的两个属性源
 * （{@link #ENFORCED_PROPERTY_SOURCE}、{@link #DERIVED_PROPERTY_SOURCE}）不读，Spring Boot 的 configurationProperties
 * 那一层只在使用者配置的那一份上重新挂一层（原来那一层看得到框架补的值）。所以解析没有副作用，装进环境的
 * {@link ApiDocsSwitchEnvironmentPostProcessor} 和装完之后要用到结果的配置类（关掉的入口、启动日志里的警告）
 * 算出来的是同一份。检查的只是启动时环境里已有的配置：{@code @PropertySource}、Spring Cloud 的 bootstrap 上下文
 * 在那之后才加进来的配置不参与，到那时才看得出的矛盾由 {@link ApiDocsSwitchConfiguration} 写进启动日志。
 *
 * @author gallop
 * @since 2026-12-06
 */
record ApiDocsSwitches(
        boolean documentsEnabled,
        boolean swaggerUiEnabled,
        boolean knife4jPageEnabled,
        String apiDocsPath,
        String swaggerUiPath,
        boolean enhancementEnabled,
        boolean productionShield,
        boolean basicAuthEnabled,
        String basicUsername,
        String basicPassword,
        boolean settingsEnabled,
        Map<String, String> settings,
        Map<String, String> derived,
        Map<String, String> enforced,
        List<String> problems,
        List<String> warnings) {

    /** 补上的属性放在这个属性源里，优先级最低：只放使用者没配置的键。 */
    static final String DERIVED_PROPERTY_SOURCE = "fastdddWebApiDocsSwitches";

    /** 要压过使用者显式配置的属性放在这个属性源里，优先级最高。 */
    static final String ENFORCED_PROPERTY_SOURCE = "fastdddWebApiDocsSwitchesEnforced";

    static final String DEFAULT_API_DOCS_PATH = "/v3/api-docs";
    static final String DEFAULT_SWAGGER_UI_PATH = "/swagger-ui.html";

    private static final String OPENAPI_ENABLED = "fastddd.web.openapi.enabled";
    private static final String API_DOCS_ENABLED = "springdoc.api-docs.enabled";
    private static final String API_DOCS_PATH = "springdoc.api-docs.path";
    private static final String SWAGGER_UI_ENABLED = "springdoc.swagger-ui.enabled";
    private static final String SWAGGER_UI_PATH = "springdoc.swagger-ui.path";
    private static final String USE_MANAGEMENT_PORT = "springdoc.use-management-port";
    private static final String KNIFE4J_PAGE_ENABLED = "fastddd.web.knife4j.enabled";
    private static final String ENHANCE = "fastddd.web.knife4j.enhance";
    private static final String KNIFE4J_ENABLE = "knife4j.enable";
    private static final String PRODUCTION = "fastddd.web.knife4j.production";
    private static final String KNIFE4J_PRODUCTION = "knife4j.production";
    private static final String BASIC_ENABLE = "fastddd.web.knife4j.basic.enable";
    private static final String KNIFE4J_BASIC_ENABLE = "knife4j.basic.enable";
    private static final String BASIC_USERNAME = "fastddd.web.knife4j.basic.username";
    private static final String KNIFE4J_BASIC_USERNAME = "knife4j.basic.username";
    private static final String BASIC_PASSWORD = "fastddd.web.knife4j.basic.password";
    private static final String KNIFE4J_BASIC_PASSWORD = "knife4j.basic.password";
    private static final String KNIFE4J_BASIC_INCLUDE = "knife4j.basic.include";
    private static final String FRAMEWORK_SETTING_PREFIX = "fastddd.web.knife4j.setting.";
    private static final String KNIFE4J_SETTING_PREFIX = "knife4j.setting.";
    private static final String SETTING_ENABLE = "fastddd.web.knife4j.setting.enable";
    /** 总开关在 {@link #FRAMEWORK_SETTING_PREFIX} 下面的那一段，规范化后的。 */
    private static final String SETTING_GROUP_SWITCH = "enable";
    private static final String CONTEXT_PATH = "server.servlet.context-path";
    private static final String SERVLET_PATH = "spring.mvc.servlet.path";
    /** 互为别名的配置键：框架的写法和 knife4j、springdoc 的写法。 */
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry(OPENAPI_ENABLED, API_DOCS_ENABLED), Map.entry(API_DOCS_ENABLED, OPENAPI_ENABLED),
            Map.entry(ENHANCE, KNIFE4J_ENABLE), Map.entry(KNIFE4J_ENABLE, ENHANCE),
            Map.entry(PRODUCTION, KNIFE4J_PRODUCTION), Map.entry(KNIFE4J_PRODUCTION, PRODUCTION),
            Map.entry(BASIC_ENABLE, KNIFE4J_BASIC_ENABLE), Map.entry(KNIFE4J_BASIC_ENABLE, BASIC_ENABLE),
            Map.entry(BASIC_USERNAME, KNIFE4J_BASIC_USERNAME), Map.entry(KNIFE4J_BASIC_USERNAME, BASIC_USERNAME),
            Map.entry(BASIC_PASSWORD, KNIFE4J_BASIC_PASSWORD), Map.entry(KNIFE4J_BASIC_PASSWORD, BASIC_PASSWORD));

    /**
     * knife4j 4.5.0 的界面设置项（{@code knife4j.setting.*}）：{@code Knife4jSetting} 的全部字段，共 25 个，
     * {@code language} 也在其中。框架写法
     * （{@code fastddd.web.knife4j.setting.*}）只认这些名字，名字写错、布尔项的值不是 true/false 都在启动时报出来。
     * 清单和 knife4j 的类是否一致有测试盯着（升级 knife4j 时跟着改）。
     *
     * <p>{@code home-custom-location} 是首页的 markdown 内容本身：同时配了 {@code enable-home-custom} 和
     * {@code home-custom-path} 时 knife4j 用那个文件的内容覆盖它，其余情况按配置的值进入文档。两项都要
     * {@code enable-home-custom=true} 页面才用（knife4j 页面自己的规则）。
     *
     * <p>没配的各项由 knife4j 按它页面的默认值处理，这里不替使用者补：只要配了任意一项，knife4j 就把整份设置
     * 写进文档，没配的项在 {@code Knife4jSetting} 的构造方法里已经是页面的默认值。
     */
    private static final List<PageSetting> PAGE_SETTINGS = List.of(
            new PageSetting("language", false),
            new PageSetting("enable-swagger-models", true),
            new PageSetting("swagger-model-name", false),
            new PageSetting("enable-reload-cache-parameter", true),
            new PageSetting("enable-after-script", true),
            new PageSetting("enable-document-manage", true),
            new PageSetting("enable-version", true),
            new PageSetting("enable-request-cache", true),
            new PageSetting("enable-filter-multipart-apis", true),
            new PageSetting("enable-filter-multipart-api-method-type", false),
            new PageSetting("enable-host", true),
            new PageSetting("enable-host-text", false),
            new PageSetting("enable-dynamic-parameter", true),
            new PageSetting("enable-debug", true),
            new PageSetting("enable-footer", true),
            new PageSetting("enable-footer-custom", true),
            new PageSetting("footer-custom-content", false),
            new PageSetting("enable-search", true),
            new PageSetting("enable-open-api", true),
            new PageSetting("enable-home-custom", true),
            new PageSetting("home-custom-path", false),
            new PageSetting("home-custom-location", false),
            new PageSetting("enable-group", true),
            new PageSetting("enable-response-code", true),
            new PageSetting("custom-code", false));

    private static final Map<String, PageSetting> PAGE_SETTINGS_BY_NAME = PAGE_SETTINGS.stream()
            .collect(Collectors.toUnmodifiableMap(PageSetting::normalisedName, Function.identity()));

    /**
     * knife4j 4.5.0 的 BasicFilter 里写死的地址规则（生产屏蔽和 Basic 认证都按它们判断，{@code knife4j.basic.include}
     * 里的自定义规则也一样，匹配的是完整的请求地址：context path、servlet path 都带上，重复的斜杠合成一个）。
     */
    private static final List<Pattern> KNIFE4J_URL_RULES = List.of(
            ".*?/doc\\.html.*",
            ".*?/v2/api-docs.*",
            ".*?/v2/api-docs-ext.*",
            ".*?/swagger-resources.*",
            ".*?/swagger-resources/configuration/ui.*",
            ".*?/swagger-resources/configuration/security.*",
            ".*?/swagger-ui.*",
            ".*?/v3/api-docs.*").stream()
            .map(rule -> Pattern.compile(rule, Pattern.CASE_INSENSITIVE))
            .toList();

    /**
     * 解析使用者配置的环境。{@code classLoader} 是应用的：knife4j 在不在类路径上、它的语言枚举是哪个类型，都按它看
     * （{@code null} 时 Spring 用线程上下文的那个）。
     */
    static ApiDocsSwitches resolve(Environment environment, ClassLoader classLoader) {
        return new Resolver(environment, classLoader).resolve();
    }

    /** 类路径上有没有 knife4j：按框架其他地方用的同一个类判断。 */
    private static boolean knife4jPresent(ClassLoader classLoader) {
        return ClassUtils.isPresent("com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j", classLoader);
    }

    /** 配置键的环境变量写法：{@code fastddd.web.openapi.enabled} → {@code FASTDDD_WEB_OPENAPI_ENABLED}。 */
    static String environmentSpelling(String key) {
        return key.toUpperCase(Locale.ROOT).replace('.', '_').replace('-', '_');
    }

    /**
     * Spring Boot 把属性源 {@code source} 里的 {@code name} 读成带点的写法 {@code key} 时为 true：拿同名、同类型、只装着这一个变量的
     * 属性源问它。{@code key} 不是带点的写法时（环境变量的名字）答 true：这个问题只拿来写提示，而 Spring Boot 对这种名字直接抛异常。
     */
    static boolean springBootReadsTheName(PropertySource<?> source, String name, String key) {
        if (!ConfigurationPropertyName.isValid(key)) {
            return true;
        }
        SystemEnvironmentPropertySource one = new SystemEnvironmentPropertySource(source.getName(), Map.of(name, ""));
        ConfigurationPropertySource only = ConfigurationPropertySources.from(one).iterator().next();
        return only.getConfigurationProperty(ConfigurationPropertyName.of(key)) != null;
    }

    /** 一个布尔开关在两边的写法。 */
    private record Switch(Boolean framework, Boolean nativeValue) {

        Boolean effective() {
            return framework != null ? framework : nativeValue;
        }

        /** 使用者写了的那一边的 key；两边都写了时取框架这一边。 */
        String configuredKey(String frameworkKey, String nativeKey) {
            return framework != null ? frameworkKey : nativeKey;
        }
    }

    /** 用户名或密码在两边的写法；空串等于没写，记成 null。 */
    private record Credentials(String framework, String nativeValue) {

        String effective() {
            return framework != null ? framework : nativeValue;
        }
    }

    /**
     * 一个写过的界面设置：规范化后的设置项名、写它的那个名字（提示里要用）、值。{@code writtenAsList}：写成了一个列表
     * （{@code knife4j.setting.enable-search[0]}），这时 {@code key} 是列表上面的名字、{@code value} 是空的。
     */
    private record Configured(String name, String key, String value, boolean writtenAsList) {
    }

    /** knife4j 的一个界面设置项：{@code knife4j.setting.*} 下的名字、是不是布尔值。 */
    private record PageSetting(String name, boolean flag) {

        String normalisedName() {
            return normalise(name);
        }
    }

    /** 界面语言这项设置的名字（规范化后的）。 */
    private static final String LANGUAGE = "language";

    /**
     * knife4j 的语言枚举（{@code OpenAPILanguageEnums}，常量 {@code ZH_CN}、{@code EN}）的名字。不直接引用这个类：
     * 类路径上没有 knife4j 时这里也要能加载（{@link #knife4jPresent}）。
     */
    private static final String LANGUAGE_ENUM = "com.github.xiaoymin.knife4j.core.enums.OpenAPILanguageEnums";

    /** 一种界面语言写成 knife4j 能绑上的值。 */
    private static String languageForKnife4j(String canonicalLanguage) {
        return "zh-CN".equals(canonicalLanguage) ? "zh-CN" : "EN";
    }

    private static String normalise(String settingName) {
        return settingName.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isBoolean(String value) {
        return "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value);
    }

    private static String quoted(List<String> keys) {
        return keys.stream().map(key -> "`" + key + "`").collect(Collectors.joining("、"));
    }

    private static String sameSettingMessage(String frameworkText, String nativeText) {
        return frameworkText + " 和 " + nativeText + " 是同一个设置的两个名字，不能写成不同的值：只保留一个，或者把两个改成一样的。";
    }

    private static final class Resolver {

        /** 只含使用者配置的环境，见 {@link #withoutTheFrameworksOwnSources}。 */
        private final Environment userConfiguration;
        private final boolean knife4jPresent;
        private final List<String> problems = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();
        private final Map<String, String> derived = new LinkedHashMap<>();
        private final Map<String, String> enforced = new LinkedHashMap<>();
        /** 配置了的界面设置：规范化后的设置项名 → 生效的值。 */
        private final Map<String, String> settings = new LinkedHashMap<>();
        /** 框架这边写了的界面设置：规范化后的设置项名 → 原始键名。 */
        private final Map<String, String> frameworkSettingKeys = new LinkedHashMap<>();
        /** knife4j 那边写了的界面设置：规范化后的设置项名 → 原始键名。 */
        private final Map<String, String> nativeSettingKeys = new LinkedHashMap<>();
        /** 要求打开增强功能的配置 key，提示里要用。 */
        private final List<String> enhancementTriggers = new ArrayList<>();
        /** 这一回解析读过的配置键，用来检查有没有用框架读不到的环境变量写法写它们。 */
        private final Set<String> readKeys = new LinkedHashSet<>();
        private Switch production;
        private Switch basic;
        private Credentials username;
        private Credentials password;
        private boolean settingsEnabled;
        private boolean enhancementEnabled;
        private boolean productionShield;
        private boolean basicAuthEnabled;
        private String basicUsername;
        private String basicPassword;

        /** knife4j 的语言枚举；类路径上没有 knife4j 时是 null（那样没有人绑定它，不用问 Spring Boot）。 */
        private final Class<?> languageEnum;

        private Resolver(Environment environment, ClassLoader classLoader) {
            this.userConfiguration = withoutTheFrameworksOwnSources(environment);
            this.knife4jPresent = knife4jPresent(classLoader);
            this.languageEnum = ClassUtils.isPresent(LANGUAGE_ENUM, classLoader)
                    ? ClassUtils.resolveClassName(LANGUAGE_ENUM, classLoader) : null;
        }

        /**
         * 只留下使用者配置的环境：框架装进环境的两个属性源（{@link ApiDocsSwitches#ENFORCED_PROPERTY_SOURCE}、
         * {@link ApiDocsSwitches#DERIVED_PROPERTY_SOURCE}）不算，其余属性源原样保留，再挂上一层 configurationProperties
         * （Spring Boot 绑定配置用的那一层，这里读配置和它保持一致）。环境里原来那一层看得到框架的属性源；它和
         * 新的这层同名，挂的时候被替换掉。
         *
         * <p>开关装进环境之后，配置类还会解析一次（要拿警告和关掉的入口）。不去掉的话，框架压上去的
         * {@code fastddd.web.knife4j.enhance = false} 这一次就成了使用者写的值，「这个开关不起作用」的警告就没了。
         */
        private static Environment withoutTheFrameworksOwnSources(Environment environment) {
            if (!(environment instanceof ConfigurableEnvironment configurable)) {
                return environment;
            }
            AbstractEnvironment userConfiguration = new AbstractEnvironment() {
                @Override
                protected void customizePropertySources(MutablePropertySources propertySources) {
                    configurable.getPropertySources().stream()
                            .filter(source -> !isPutByTheFramework(source))
                            .forEach(propertySources::addLast);
                }
            };
            ConfigurationPropertySources.attach(userConfiguration);
            return userConfiguration;
        }

        /** 是框架装进环境的属性源：压过使用者配置的那一份（ENFORCED），和补缺的那一份（DERIVED）。 */
        private static boolean isPutByTheFramework(PropertySource<?> source) {
            return ENFORCED_PROPERTY_SOURCE.equals(source.getName())
                    || DERIVED_PROPERTY_SOURCE.equals(source.getName());
        }

        ApiDocsSwitches resolve() {
            Switch documents = alias(OPENAPI_ENABLED, API_DOCS_ENABLED);
            boolean documentsEnabled = !Boolean.FALSE.equals(documents.effective());
            copyToTheMissingSide(documents, OPENAPI_ENABLED, API_DOCS_ENABLED);

            Boolean swaggerUi = bool(SWAGGER_UI_ENABLED);
            boolean swaggerUiEnabled = !Boolean.FALSE.equals(swaggerUi);
            if (!documentsEnabled) {
                // springdoc 注册 swagger-ui 要有接口文档的配置类（它只在接口文档开着时注册），文档关着时 swagger-ui 开不了
                if (swaggerUi == null) {
                    derived.put(SWAGGER_UI_ENABLED, "false");
                } else if (swaggerUi) {
                    enforced.put(SWAGGER_UI_ENABLED, "false");
                    warnings.add("接口文档关着（`" + documents.configuredKey(OPENAPI_ENABLED, API_DOCS_ENABLED)
                            + " = false`），swagger-ui 页面却开着（`" + SWAGGER_UI_ENABLED
                            + " = true`）：swagger-ui 离开接口文档用不了，一起关掉了。要去掉这条提示，把它删掉或者改成 false。");
                }
                swaggerUiEnabled = false;
            }
            String apiDocsPath = path(API_DOCS_PATH, DEFAULT_API_DOCS_PATH);
            String swaggerUiPath = path(SWAGGER_UI_PATH, DEFAULT_SWAGGER_UI_PATH);
            boolean knife4jPageEnabled = !Boolean.FALSE.equals(bool(KNIFE4J_PAGE_ENABLED));
            warnAboutTheKnife4jPage(documentsEnabled, knife4jPageEnabled, apiDocsPath);

            boolean productionShield = false;
            boolean basicAuthEnabled = false;
            String basicUsername = null;
            String basicPassword = null;
            boolean enhancementEnabled = false;
            if (documentsEnabled) {
                resolveEnhancement(apiDocsPath);
                productionShield = this.productionShield;
                basicAuthEnabled = this.basicAuthEnabled;
                basicUsername = this.basicUsername;
                basicPassword = this.basicPassword;
                enhancementEnabled = this.enhancementEnabled;
            } else {
                switchEnhancementOffWithTheDocuments();
            }

            warnAboutEnvironmentVariableSpellingsThatCannotBeRead();
            warnAboutEnvironmentVariableNamesSpringBootCannotRead();

            return new ApiDocsSwitches(documentsEnabled, swaggerUiEnabled, knife4jPageEnabled, apiDocsPath,
                    swaggerUiPath, enhancementEnabled, productionShield,
                    basicAuthEnabled, basicUsername, basicPassword, settingsEnabled,
                    Map.copyOf(settings), Map.copyOf(derived), Map.copyOf(enforced),
                    List.copyOf(problems), List.copyOf(warnings));
        }

        /**
         * 用了环境变量的写法、Spring Boot 却读不到的配置，提示一下，不然写了没有任何动静。读不到的只有写在配置文件里的
         * （{@code KNIFE4J_ENABLE}）。这种写法 Spring Boot 只在装环境变量的属性源里认：springdoc、knife4j 的配置绑不到，
         * 这里也不读，不然就成了「框架认、knife4j 不认」。改法是写成带点的。
         *
         * <p>装环境变量的属性源（{@link SystemEnvironmentPropertySource}）不查：环境变量的写法在那里就是对的写法，名字大小写
         * 混着写的（{@code Knife4j_Enable}）Spring Boot 也读得到。名字本身读不到的（{@code KNIFE4J_SETTING__ENABLE_SEARCH}）由
         * {@link #warnAboutEnvironmentVariableNamesSpringBootCannotRead()} 提示。框架读开关和界面设置走的都是 Spring Boot
         * 这一套，两边读到的相同。
         *
         * <p>名字写错的设置项不归这里（配置文件里的 {@code knife4j_setting_enable_serach}）：这里只能建议把下划线换成点，
         * 对写错的名字那个写法也是错的。它按「不是 knife4j 的界面设置项」提示，那边列出可用的设置项（{@link #resolveSettings()}）。
         */
        private void warnAboutEnvironmentVariableSpellingsThatCannotBeRead() {
            if (!(userConfiguration instanceof ConfigurableEnvironment configurable)) {
                return;
            }
            Map<String, String> found = new LinkedHashMap<>();
            for (PropertySource<?> source : configurable.getPropertySources()) {
                if (!(source instanceof EnumerablePropertySource<?> enumerable)
                        || source instanceof SystemEnvironmentPropertySource) {
                    continue;
                }
                for (String name : enumerable.getPropertyNames()) {
                    String dotted = dottedSpellingOfAnEnvironmentVariable(name);
                    if (dotted != null) {
                        found.putIfAbsent(name, dotted);
                    }
                }
            }
            if (found.isEmpty()) {
                return;
            }
            warnings.add("这些配置用了环境变量的写法（" + quoted(new ArrayList<>(found.keySet()))
                    + "），写在配置文件里 Spring Boot 读不到，不会生效。改成带点的写法："
                    + found.entrySet().stream()
                    .map(entry -> "`" + entry.getKey() + "` 改成 `" + entry.getValue() + "`")
                    .collect(Collectors.joining("、")) + "。" + noteAboutTheSettingsGroupSwitch(found.values()));
        }

        /**
         * 环境变量的名字 Spring Boot 读不到的（{@code KNIFE4J_SETTING__ENABLE_SEARCH}、{@code SPRINGDOC__API_DOCS_ENABLED}）：
         * springdoc、knife4j 读不到，框架也不读。提示一下，不然写了没有任何动静——以为关掉的接口文档其实开着。
         *
         * <p>有一个例外要说在提示里：配置文件里的占位符按名字取值，不看名字合不合规范
         * （{@code springdoc.api-docs.enabled: ${SPRINGDOC__API_DOCS_ENABLED:true}}），这样的变量是有效果的，改名字时占位符里的
         * 名字要一起改。所以不写「不会有任何效果」，只说它不会当成配置生效。
         *
         * <p>读得到读不到问 Spring Boot 自己（{@link ApiDocsSwitches#springBootReadsTheName}），不在这里照它的规则推一遍：它把环境变量的
         * 名字按下划线切开、每段转成小写，再去对带点的写法，段数要对得上，空的那一段不算。所以大小写混着写的
         * （{@code Knife4j_Enable}）、多打了下划线的（{@code KNIFE4J__ENABLE}）都读得到；带点的写法里有一段带横线的
         * （{@code enable-search}、{@code api-docs}），环境变量里这一段中间多一个下划线就多出一段
         * （{@code KNIFE4J_SETTING__ENABLE_SEARCH}、{@code SPRINGDOC__API_DOCS_ENABLED}），读不到。读得到的都不提示。
         *
         * <p>名字去掉下划线和横线以后和某个配置的环境变量写法一样的，就认为是想写它：读不到就提示。
         *
         * <p>类型是 {@link SystemEnvironmentPropertySource} 的属性源都看。Spring Boot 认不认里面的环境变量写法，除了类型
         * 还看属性源的名字（{@code systemEnvironment}）：名字不是的，大小写混着写的读不到，只有全大写的读得到。
         * 写在配置文件里的由 {@link #warnAboutEnvironmentVariableSpellingsThatCannotBeRead()} 提示，两边不重复。
         */
        private void warnAboutEnvironmentVariableNamesSpringBootCannotRead() {
            if (!(userConfiguration instanceof ConfigurableEnvironment configurable)) {
                return;
            }
            Map<String, String> found = new LinkedHashMap<>();
            List<String> advisedKeys = new ArrayList<>();
            for (PropertySource<?> source : configurable.getPropertySources()) {
                if (!(source instanceof SystemEnvironmentPropertySource)
                        || !(source instanceof EnumerablePropertySource<?> enumerable)) {
                    continue;
                }
                for (String name : enumerable.getPropertyNames()) {
                    for (String key : readKeys) {
                        if (squashed(name).equalsIgnoreCase(squashed(environmentSpelling(key)))
                                && !springBootReadsTheName(source, name, key)) {
                            found.putIfAbsent(name, environmentSpelling(key));
                            advisedKeys.add(key);
                        }
                    }
                }
            }
            if (found.isEmpty()) {
                return;
            }
            warnings.add("这些环境变量的名字 Spring Boot 读不到（" + quoted(new ArrayList<>(found.keySet()))
                    + "），不会当成配置生效。如果不是只拿来给 `${…}` 占位符提供值，改成："
                    + found.entrySet().stream()
                    .map(entry -> "`" + entry.getKey() + "` 改成 `" + entry.getValue() + "`")
                    .collect(Collectors.joining("、")) + "。" + noteAboutTheSettingsGroupSwitch(advisedKeys));
        }

        /**
         * 这两条提示建议改成的如果是框架写法的界面设置项、而界面设置的总开关（{@link #SETTING_ENABLE}）又关着，要多说一句：
         * 总开关关着时框架写法的设置项不生效，照着改了也没有动静，还得知道路在哪里。{@code keys} 是带点的写法。
         * 只管界面设置项：开关（{@code fastddd.web.knife4j.enhance}）不归总开关管。
         */
        private String noteAboutTheSettingsGroupSwitch(Collection<String> keys) {
            boolean advisesAPageSetting = keys.stream().anyMatch(key -> key.startsWith(FRAMEWORK_SETTING_PREFIX)
                    && !SETTING_ENABLE.equals(key));
            if (settingsEnabled || !advisesAPageSetting) {
                return "";
            }
            return "界面设置的总开关（`" + SETTING_ENABLE + "`）关着，框架写法的界面设置项不生效：要用它们就把总开关打开，"
                    + "或者写成 knife4j 自己的写法（`knife4j.setting.` 加上设置项的名字）。";
        }

        /** 名字去掉下划线和横线：比较的时候这两种分隔符都不看，Spring Boot 比较带点的写法时也不看横线。 */
        private static String squashed(String name) {
            return name.replace("_", "").replace("-", "");
        }

        /**
         * 一个键是不是框架读的某个配置（或者某个界面设置项）的环境变量写法；是的话返回它带点的写法。
         * 名字里多打了一个下划线的也算（{@code SPRINGDOC__API_DOCS_ENABLED}）：写法和全大写的差一点，Spring Boot 一样读不到。
         * 带点的写法已经配了的不算：环境变量写法的键有时只是拿来当占位符的来源
         * （{@code fastddd.web.knife4j.basic.password: ${KNIFE4J_BASIC_PASSWORD}}）。
         *
         * <p>名字写错的设置项（{@code knife4j_setting_enable_serach}）不在这里提示，按「不是界面设置项」走
         * （{@link #resolveSettings()}）：这里只能给出把下划线换成点的写法，对写错的名字那个写法也是错的。
         */
        private String dottedSpellingOfAnEnvironmentVariable(String name) {
            for (String key : readKeys) {
                if (squashed(name).equalsIgnoreCase(squashed(environmentSpelling(key))) && !isConfigured(key)) {
                    return key;
                }
            }
            return null;
        }

        /** 一个配置在两种写法下有没有写过。 */
        private boolean isConfigured(String key) {
            if (userConfiguration.getProperty(key) != null) {
                return true;
            }
            String alias = ALIASES.get(key);
            return alias != null && userConfiguration.getProperty(alias) != null;
        }

        // ---------- 读配置 ----------

        /**
         * 读一个配置，和 Spring Boot 绑定 knife4j、springdoc 的配置时读到的一样。只传带点的写法（{@code knife4j.setting.language}）：
         * 读过的名字记在 {@link #readKeys} 里，写「环境变量的名字 Spring Boot 读不到」的提示时会拿它们去问 Spring Boot。
         */
        private String raw(String key) {
            readKeys.add(key);
            return userConfiguration.getProperty(key);
        }

        /** 读一个布尔配置：没配置返回 null；不是 true/false 记一个问题并返回 null。 */
        private Boolean bool(String key) {
            String value = raw(key);
            if (value == null) {
                return null;
            }
            if ("true".equalsIgnoreCase(value)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(value)) {
                return Boolean.FALSE;
            }
            problems.add("`" + key + "` 的值只能是 true 或 false，现在是「" + value + "」。");
            return null;
        }

        private String path(String key, String fallback) {
            String value = raw(key);
            if (isBlank(value)) {
                return fallback;
            }
            return value.startsWith("/") ? value : "/" + value;
        }

        /** 规则 1（布尔开关）：两边都写了且不同，记一个问题。 */
        private Switch alias(String frameworkKey, String nativeKey) {
            Boolean framework = bool(frameworkKey);
            Boolean nativeValue = bool(nativeKey);
            if (framework != null && nativeValue != null && !framework.equals(nativeValue)) {
                problems.add(sameSettingMessage("`" + frameworkKey + "` = " + framework,
                        "`" + nativeKey + "` = " + nativeValue));
            }
            return new Switch(framework, nativeValue);
        }

        /** 规则 1（用户名、密码）：两边都写了非空且不同的值，记一个问题。值不写进提示，密码不能出现在启动日志里。 */
        private Credentials credentials(String frameworkKey, String nativeKey) {
            String framework = raw(frameworkKey);
            String nativeValue = raw(nativeKey);
            boolean frameworkSet = !isBlank(framework);
            boolean nativeSet = !isBlank(nativeValue);
            if (frameworkSet && nativeSet && !framework.equals(nativeValue)) {
                problems.add("`" + frameworkKey + "` 和 `" + nativeKey + "` 是同一个设置的两个名字，"
                        + "两处写的值不同：只保留一个，或者把两个改成一样的。");
            }
            return new Credentials(frameworkSet ? framework : null, nativeSet ? nativeValue : null);
        }

        /** 两边写的是同一个开关：一边写了、另一边没写时，把没写的那一边补进环境。 */
        private void copyToTheMissingSide(Switch value, String frameworkKey, String nativeKey) {
            if (value.effective() == null) {
                return;
            }
            if (value.nativeValue() == null) {
                derived.put(nativeKey, value.effective().toString());
            }
            if (value.framework() == null) {
                derived.put(frameworkKey, value.effective().toString());
            }
        }

        /** 框架这边写了账号或密码、knife4j 那边没写时补给 knife4j；那边写了空串也算没写，这时要压过它。 */
        private void copyCredentialsToKnife4j(Credentials value, String frameworkKey, String nativeKey) {
            if (value.effective() == null || value.nativeValue() != null) {
                return;
            }
            if (raw(nativeKey) == null) {
                derived.put(nativeKey, value.effective());
            } else {
                enforced.put(nativeKey, value.effective());
            }
        }

        // ---------- knife4j 增强 ----------

        /**
         * 接口文档关着：knife4j 的增强 Bean 要注入 springdoc 的属性 Bean，文档关着时这个 Bean 不存在，开着增强
         * 应用会启动失败。所以增强开着（knife4j.enable 或 fastddd.web.knife4j.enhance 写了 true）时强行关掉并给出
         * 警告。
         *
         * <p>生产屏蔽、Basic 认证和界面设置都要增强才起作用，这时同样不启动：配了就给出一条警告，写明哪些配置
         * 不起作用。规则 1（两边写成不同的值）和取值校验照常做；「显式关了增强却配了增强功能」和「Basic 认证要有账号」
         * 不查，因为文档关着时增强本来就开不了，这些配置本来就不生效。
         */
        private void switchEnhancementOffWithTheDocuments() {
            Switch enhancement = alias(ENHANCE, KNIFE4J_ENABLE);
            readEnhancementFeatures();
            if (Boolean.TRUE.equals(enhancement.framework())) {
                enforced.put(ENHANCE, "false");
            }
            if (Boolean.TRUE.equals(enhancement.effective()) && !Boolean.FALSE.equals(enhancement.nativeValue())) {
                enforced.put(KNIFE4J_ENABLE, "false");
                warnings.add("接口文档关着，knife4j 的增强功能没有启动（`"
                        + enhancement.configuredKey(ENHANCE, KNIFE4J_ENABLE) + " = true` 不起作用）：它依赖接口文档。");
            }
            if (!enhancementTriggers.isEmpty()) {
                warnings.add("接口文档关着，knife4j 的生产屏蔽、Basic 认证和界面设置不起作用（它们都依赖接口文档）："
                        + quoted(enhancementTriggers) + "。");
            }
        }

        private void warnAboutTheKnife4jPage(boolean documentsEnabled, boolean knife4jPageEnabled, String apiDocsPath) {
            if (!documentsEnabled || !knife4jPageEnabled) {
                return;
            }
            if (!DEFAULT_API_DOCS_PATH.equals(apiDocsPath)) {
                warnings.add("接口文档地址是 " + API_DOCS_PATH + " = " + apiDocsPath + "，knife4j 页面只会去 "
                        + DEFAULT_API_DOCS_PATH + " 取文档，打不开。要用 knife4j 页面就不要改接口文档地址。");
            }
            if ("true".equalsIgnoreCase(raw(USE_MANAGEMENT_PORT))) {
                warnings.add("文档放在管理端口上（" + USE_MANAGEMENT_PORT + " = true）时 knife4j 页面用不了："
                        + "它只从业务端口取文档。");
            }
        }

        /** 规则 2、规则 3，以及界面设置的折算。只在接口文档开着时调用。 */
        private void resolveEnhancement(String apiDocsPath) {
            Switch enhancement = alias(ENHANCE, KNIFE4J_ENABLE);
            readEnhancementFeatures();

            // 规则 2：没写增强开关时，配了增强功能就自动打开
            enhancementEnabled = enhancement.effective() == null
                    ? !enhancementTriggers.isEmpty()
                    : enhancement.effective();
            if (!enhancementEnabled) {
                if (!enhancementTriggers.isEmpty()) {
                    problems.add("增强模式被显式关掉了（`" + enhancement.configuredKey(ENHANCE, KNIFE4J_ENABLE)
                            + "` = false），却配置了只有增强模式才有的功能：" + quoted(enhancementTriggers)
                            + "。去掉这个 false，或者去掉这些配置。");
                }
                return;
            }
            if (!knife4jPresent) {
                if (enhancement.effective() != null) {
                    enhancementTriggers.add(0, enhancement.configuredKey(ENHANCE, KNIFE4J_ENABLE));
                }
                problems.add("配置要求 knife4j 的增强功能（" + quoted(enhancementTriggers) + "），但类路径上没有 knife4j。"
                        + "把 knife4j-openapi3-jakarta-spring-boot-starter 依赖加回来，或者去掉这些配置。");
                this.enhancementEnabled = false;
                return;
            }
            this.enhancementEnabled = true;

            if (enhancement.effective() == null) {
                // 自动打开的增强两边都写上，框架的 Knife4jProperties 报告的才是实际生效的值
                derived.put(KNIFE4J_ENABLE, "true");
                derived.put(ENHANCE, "true");
            } else {
                copyToTheMissingSide(enhancement, ENHANCE, KNIFE4J_ENABLE);
            }
            copyToTheMissingSide(production, PRODUCTION, KNIFE4J_PRODUCTION);
            copyToTheMissingSide(basic, BASIC_ENABLE, KNIFE4J_BASIC_ENABLE);
            copyCredentialsToKnife4j(username, BASIC_USERNAME, KNIFE4J_BASIC_USERNAME);
            copyCredentialsToKnife4j(password, BASIC_PASSWORD, KNIFE4J_BASIC_PASSWORD);
            copySettingsToKnife4j();

            // 规则 3
            if (basicAuthEnabled && (isBlank(basicUsername) || isBlank(basicPassword))) {
                problems.add("接口文档的 Basic 认证开着（`" + basic.configuredKey(BASIC_ENABLE, KNIFE4J_BASIC_ENABLE)
                        + "` = true），但没有配置用户名和密码。两样都要有，写在哪一边都行：`"
                        + KNIFE4J_BASIC_USERNAME + "`、`" + KNIFE4J_BASIC_PASSWORD + "`，或者 `"
                        + BASIC_USERNAME + "`、`" + BASIC_PASSWORD
                        + "`。knife4j 在没有账号时会使用它内置的默认账号，FastDDD 不允许这样启动。");
            }

            // 生产屏蔽和 Basic 认证只认 knife4j 写死的地址规则，接口文档换了地址就保护不到
            String requestUri = requestUri(apiDocsPath);
            if (productionShield && !coveredByKnife4j(requestUri, List.of())) {
                problems.add("生产屏蔽开着（`" + production.configuredKey(PRODUCTION, KNIFE4J_PRODUCTION)
                        + "` = true），但接口文档地址是 `" + API_DOCS_PATH + "` = " + apiDocsPath + "。"
                        + "knife4j 的屏蔽只认 /doc.html、/swagger-ui 和 /v3/api-docs 这几个默认地址，"
                        + "换地址后接口文档不会被屏蔽。改回默认地址，或者去掉生产屏蔽。");
            }
            if (basicAuthEnabled && !coveredByKnife4j(requestUri, basicAuthIncludeRules())) {
                problems.add("接口文档的 Basic 认证开着（`" + basic.configuredKey(BASIC_ENABLE, KNIFE4J_BASIC_ENABLE)
                        + "` = true），但接口文档地址是 `" + API_DOCS_PATH + "` = " + apiDocsPath
                        + "，不在 knife4j 的保护范围里（默认只保护 /doc.html、/swagger-ui 和 /v3/api-docs）。"
                        + "在 `" + KNIFE4J_BASIC_INCLUDE + "` 里加上能匹配请求地址 " + requestUri
                        + " 的规则（规则要匹配完整的请求地址，带 context path 和 servlet path），或者改回默认地址。");
            }
        }

        /**
         * 接口文档的完整请求地址：context path、servlet path 和接口文档地址连起来，连续的斜杠合成一个
         * （knife4j 匹配规则之前也这样处理）。knife4j 的过滤器拿它去比生产屏蔽和 Basic 认证的规则。
         */
        private String requestUri(String apiDocsPath) {
            String servletPath = path(SERVLET_PATH, "/");
            if (servletPath.endsWith("/*")) {
                servletPath = servletPath.substring(0, servletPath.length() - 2);
            }
            return (path(CONTEXT_PATH, "/") + servletPath + apiDocsPath).replaceAll("/+", "/");
        }

        /**
         * 读增强相关的全部配置：规则 1 的比对、取值校验，并记下要求打开增强的配置 key
         * （{@link #enhancementTriggers}）。只读不折算，接口文档开着、关着都要读。
         */
        private void readEnhancementFeatures() {
            production = alias(PRODUCTION, KNIFE4J_PRODUCTION);
            basic = alias(BASIC_ENABLE, KNIFE4J_BASIC_ENABLE);
            username = credentials(BASIC_USERNAME, KNIFE4J_BASIC_USERNAME);
            password = credentials(BASIC_PASSWORD, KNIFE4J_BASIC_PASSWORD);
            settingsEnabled = resolveSettings();
            productionShield = Boolean.TRUE.equals(production.effective());
            basicAuthEnabled = Boolean.TRUE.equals(basic.effective());
            basicUsername = username.effective();
            basicPassword = password.effective();

            if (productionShield) {
                enhancementTriggers.add(production.configuredKey(PRODUCTION, KNIFE4J_PRODUCTION));
            }
            if (basicAuthEnabled) {
                enhancementTriggers.add(basic.configuredKey(BASIC_ENABLE, KNIFE4J_BASIC_ENABLE));
            }
            enhancementTriggers.addAll(settings.keySet().stream().map(this::settingKey).toList());
        }

        /** 一个配置了的界面设置在提示里用的 key：框架这边写了就用框架的 key，否则用 knife4j 的。 */
        private String settingKey(String name) {
            return frameworkSettingKeys.getOrDefault(name, nativeSettingKeys.getOrDefault(name,
                    KNIFE4J_SETTING_PREFIX + name));
        }

        // ---------- 界面设置 ----------

        /**
         * 把两边的界面设置合成一份，写进 {@link #settings}。返回框架这边设置的总开关是否开着。
         * 总开关（{@code fastddd.web.knife4j.setting.enable}）关着时，框架这边的设置项不参与：不比对、不校验、
         * 不补进环境。
         *
         * <p>knife4j 那边名字写错的、写成了列表的设置项 knife4j 自己不读、也不报错：这里提示一下，并且不算作「配了增强功能」。
         * 框架这边写错了、写成列表了是启动失败，和框架写法的取值校验一致。
         *
         * <p>取值只校验框架写法，knife4j 那边只校验语言：语言要由框架压成 knife4j 绑得上的写法，不查就压，写错的会被悄悄换成英文。
         * 布尔项在 knife4j 那边写了 yes、on 的 Spring Boot 也绑得上（1.1.3 里就是这样用的）；写了空值的它绑不上，应用起不来。
         *
         * <p>空的语言两种写法下都不算配置，只提示：语言在 knife4j 里是枚举，Spring Boot 把空的枚举值当成没写
         * （布尔项是基本类型，空值它绑不上，所以两者不一样）。配置模板渲染出来的空值很常见，按写错了报的话这些应用升级后起不来。
         */
        private boolean resolveSettings() {
            boolean enabled = !Boolean.FALSE.equals(bool(SETTING_ENABLE));
            for (Configured configured : configuredSettings(false).values()) {
                if (!PAGE_SETTINGS_BY_NAME.containsKey(configured.name())) {
                    warnings.add("`" + configured.key() + "` 不是 knife4j 的界面设置项（名字写错了，或者是别的版本才有的），"
                            + "knife4j 不读它，不会有任何效果。可用的有：" + availableSettings() + "。");
                    continue;
                }
                if (configured.writtenAsList()) {
                    warnings.add(writtenAsList(configured.key()) + "，knife4j 读不到，不会有任何效果。");
                    continue;
                }
                if (blankLanguage(configured)) {
                    continue;
                }
                // knife4j 那边只查语言，布尔项不查（见上面的说明）
                if (LANGUAGE.equals(configured.name()) && knife4jCannotReadTheLanguage(configured.value())) {
                    problems.add(languageProblem(configured.key(), configured.value()));
                    continue;
                }
                settings.put(configured.name(), effectiveValue(configured.name(), configured.value()));
                nativeSettingKeys.put(configured.name(), configured.key());
            }
            // 总开关关着时框架这边的设置项不参与。带点的写法还是记下读过：提示「配置文件里用了环境变量的写法」
            // 「环境变量的名字 Spring Boot 读不到」时，靠「读过哪些配置」来找它想写的是哪一项
            if (!enabled) {
                for (PageSetting setting : PAGE_SETTINGS) {
                    readKeys.add(FRAMEWORK_SETTING_PREFIX + setting.name());
                }
                return false;
            }
            for (Map.Entry<String, Configured> entry : configuredSettings(true).entrySet()) {
                String name = entry.getKey();
                Configured configured = entry.getValue();
                PageSetting known = PAGE_SETTINGS_BY_NAME.get(name);
                if (known == null) {
                    problems.add("`" + configured.key() + "` 不是 knife4j 的界面设置项。可用的有："
                            + availableSettings() + "。");
                    continue;
                }
                if (configured.writtenAsList()) {
                    problems.add(writtenAsList(configured.key()) + "。");
                    continue;
                }
                if (blankLanguage(configured)) {
                    continue;
                }
                if (known.flag() && !isBoolean(configured.value())) {
                    problems.add("`" + configured.key() + "` 的值只能是 true 或 false，现在是「"
                            + configured.value() + "」。");
                    continue;
                }
                if (LANGUAGE.equals(name) && knife4jCannotReadTheLanguage(configured.value())) {
                    problems.add(languageProblem(configured.key(), configured.value()));
                    continue;
                }
                String value = effectiveValue(name, configured.value());
                String nativeValue = settings.get(name);
                if (nativeValue != null) {
                    boolean same = known.flag() ? value.equalsIgnoreCase(nativeValue) : value.equals(nativeValue);
                    if (!same) {
                        problems.add(sameSettingMessage("`" + configured.key() + "` = " + configured.value(),
                                "`" + nativeSettingKeys.get(name) + "` = " + nativeValue));
                    } else {
                        frameworkSettingKeys.put(name, configured.key());
                    }
                    continue;
                }
                settings.put(name, value);
                frameworkSettingKeys.put(name, configured.key());
            }
            return true;
        }

        /** 可用的界面设置项的名字，提示里用。 */
        private static String availableSettings() {
            return PAGE_SETTINGS.stream().map(PageSetting::name).collect(Collectors.joining("、"));
        }

        /**
         * 语言是空的：不算配置，提示一次，返回 true；不是语言、或者不是空的，返回 false。Spring Boot 给 knife4j 绑定配置时
         * 把空的枚举值当成没写，这里照它，knife4j 用它页面的默认语言。
         */
        private boolean blankLanguage(Configured configured) {
            if (!LANGUAGE.equals(configured.name()) || !isBlank(configured.value())) {
                return false;
            }
            warnings.add("`" + configured.key() + "` 的值是空的，按没配置处理，knife4j 用它页面的默认语言。");
            return true;
        }

        /**
         * 语言的值 knife4j 读不懂：Spring Boot 绑定它的语言枚举时绑不上，也不是 knife4j 文档里的写法（{@link #canonicalLanguage}）。
         * 类路径上没有 knife4j 时没有人绑定它的语言，不查：配了界面设置项这件事由「类路径上没有 knife4j」那一条去说。
         */
        private boolean knife4jCannotReadTheLanguage(String value) {
            return languageEnum != null && canonicalLanguage(value) == null;
        }

        /**
         * 界面语言的两种取值，按 knife4j 页面自己的写法：{@code zh-CN}、{@code en-US}；别的值返回 null。
         *
         * <p>认值有两条规矩，合起来正好是「knife4j 读得懂的不拦，读不懂的报出来」：
         * <ul>
         * <li>knife4j 文档里的写法：大小写和 {@code -}、{@code _} 不敏感，首尾的空白不看，{@code en} 也算英文。{@code en-US}
         *     这种写法 knife4j 自己绑不上（它的枚举里中文的常量名是 {@code ZH_CN}，英文的却是 {@code EN}，Spring Boot 绑定
         *     枚举时只拿常量名去比），所以要多认一条，再折算成它绑得上的（{@link #languageForKnife4j}）。</li>
         * <li>Spring Boot 给 knife4j 绑定这个枚举时认得的写法（{@link #languageSpringBootBinds}）：它很宽松，首尾的空白不看，
         *     大小写不看，只比字母和数字，{@code zh-CN }（多一个空格）、{@code zh.cn}、{@code E.N} 都绑得上。这些值 knife4j
         *     读得懂，1.1.3 上这样写的应用起得来，所以不拦；绑成哪种语言也听它的。</li>
         * </ul>
         * 首尾的空白两条规矩都不看：{@code en-US } 和 {@code zh-CN } 一样是多了一个空格的英文、中文，不能因为 knife4j 文档里的
         * 写法 Spring Boot 绑不上，就把它报成写错了。空值不归这里：空的语言不算配置（{@link #resolveSettings()}）。
         */
        private String canonicalLanguage(String value) {
            String normalised = normalise(value.strip());
            if ("zhcn".equals(normalised)) {
                return "zh-CN";
            }
            if ("enus".equals(normalised) || "en".equals(normalised)) {
                return "en-US";
            }
            return switch (languageSpringBootBinds(value)) {
                case "ZH_CN" -> "zh-CN";
                case "EN" -> "en-US";
                case null, default -> null;
            };
        }

        /**
         * Spring Boot 给 knife4j 绑定语言（枚举）时，这个值绑成哪个常量；绑不上（或者类路径上没有 knife4j）返回 null。
         * 直接问它绑定配置用的那套转换（{@link ApplicationConversionService}），不照它的规矩在这里推一遍：它哪一天改了规矩，
         * 这里问到的还是它现在的答案。绑不上时它抛 {@link ConversionException}，这里接住。
         */
        private String languageSpringBootBinds(String value) {
            if (languageEnum == null) {
                return null;
            }
            Object bound;
            try {
                bound = ApplicationConversionService.getSharedInstance().convert(value, languageEnum);
            } catch (ConversionException ex) {
                return null;
            }
            return bound instanceof Enum<?> constant ? constant.name() : null;
        }

        /** 界面语言写得不对时要说的话。两种写法用同一句：knife4j 的语言只有中文和英文，别的值它自己绑不上。 */
        private static String languageProblem(String key, String value) {
            return "`" + key + "` 的值只能是 zh-CN 或 en-US，现在是「" + value + "」。";
        }

        /** 一个界面设置项写成了列表：Spring Boot 给 knife4j 绑定配置时不读列表里的值。 */
        private static String writtenAsList(String key) {
            return "`" + key + "` 写成了一个列表，界面设置项只能写一个值";
        }

        /** 一个设置项生效的值：语言统一成 knife4j 页面上的写法（zh-CN、en-US），两边的写法不同也比得出是不是同一个值；其余原样。 */
        private String effectiveValue(String name, String value) {
            String language = LANGUAGE.equals(name) ? canonicalLanguage(value) : null;
            return language != null ? language : value;
        }

        /**
         * 框架这边写了的设置项补给 knife4j。没配的各项由 knife4j 按它页面的默认值处理，这里不补。
         *
         * <p>语言直接写在 knife4j 那边、写的又是它文档里的写法（{@code en-US}）时，knife4j 自己绑不上
         * （见 {@link #canonicalLanguage}）：压成它绑得上的写法。
         */
        private void copySettingsToKnife4j() {
            for (String name : frameworkSettingKeys.keySet()) {
                if (!nativeSettingKeys.containsKey(name)) {
                    String value = LANGUAGE.equals(name)
                            ? languageForKnife4j(settings.get(name))
                            : settings.get(name);
                    derived.put(KNIFE4J_SETTING_PREFIX + PAGE_SETTINGS_BY_NAME.get(name).name(), value);
                }
            }
            String nativeLanguageKey = nativeSettingKeys.get(LANGUAGE);
            if (nativeLanguageKey != null) {
                String bindable = languageForKnife4j(settings.get(LANGUAGE));
                // 这个名字是 Spring Boot 读到的那一处（可能是环境变量的名字，Knife4j_Setting_Language）：只取值，
                // 不走 raw()。记进 readKeys 的名字会拿去问 Spring Boot 读得到读不到，问的必须是带点的写法。
                if (!bindable.equals(userConfiguration.getProperty(nativeLanguageKey))) {
                    enforced.put(KNIFE4J_SETTING_PREFIX + LANGUAGE, bindable);
                }
            }
        }

        /**
         * 某一边配置了的界面设置：规范化后的设置项名 → 配置。knife4j 有的设置项是一个一个问 Spring Boot 的：绑定 knife4j 的
         * 配置时读没读到这一项，读到的是哪个名字（{@link #propertySpringBootReads}）。值和提示里引用的写法都是它读到的那个。
         * 不按属性源里列出来的名字自己认一处：那样会把并不存在的矛盾报出来（{@code Knife4j_Setting_EnableSearch=false} 和
         * {@code KNIFE4J_SETTING_ENABLE_SEARCH=true} 同时存在时，Spring Boot 读的是 true），值写成占位符的设置
         * （{@code enable-search: ${SEARCH:false}}）还会被当成对不上而悄悄丢掉。
         *
         * <p>Spring Boot 读不到的写法自然不算（{@code KNIFE4J_SETTING__ENABLE_SEARCH}）：knife4j 读不到它，算进去就成了
         * 「增强自动打开、设置却没生效」。这种写法由 {@link #warnAboutEnvironmentVariableNamesSpringBootCannotRead()} 提示。
         *
         * <p>名字写错的设置项没有「读没读到」可问（Spring Boot 只认得 knife4j 有的那些），要列出属性源里的名字才找得到：
         * 取先列出来的那一处，值取原样。环境变量的写法在哪种属性源里都认，名字不分大小写（少认一种写法，写错的就没有人提示）：
         * 写在配置文件里的 Spring Boot 读不到，但写的人是想写一个设置项，要按「名字写错了」提示，并给出可用的设置项。
         * 写成了列表的也是从这里认出来（{@link #settingWrittenAsAList}）。框架这边前缀下面的总开关
         * （{@code fastddd.web.knife4j.setting.enable}）不是界面设置项，不算在里面。
         */
        private Map<String, Configured> configuredSettings(boolean frameworkSide) {
            Map<String, Configured> found = new LinkedHashMap<>();
            if (!(userConfiguration instanceof ConfigurableEnvironment configurable)) {
                return found;
            }
            String dotted = frameworkSide ? FRAMEWORK_SETTING_PREFIX : KNIFE4J_SETTING_PREFIX;
            String variable = environmentSpelling(dotted);
            for (PropertySource<?> source : configurable.getPropertySources()) {
                if (!(source instanceof EnumerablePropertySource<?> enumerable)) {
                    continue;
                }
                for (String name : enumerable.getPropertyNames()) {
                    String setting = settingName(name, dotted, variable);
                    // 列表上面的名字是一个设置项时，带序号的名字本身不会是设置项（规范化以后带着 [0]）
                    String list = settingWrittenAsAList(name, dotted, variable);
                    if (list != null) {
                        found.putIfAbsent(list, new Configured(list, name.substring(0, name.indexOf('[')), "", true));
                    } else if (setting != null && !PAGE_SETTINGS_BY_NAME.containsKey(setting)
                            && !(frameworkSide && SETTING_GROUP_SWITCH.equals(setting))) {
                        found.putIfAbsent(setting,
                                new Configured(setting, name, String.valueOf(source.getProperty(name)), false));
                    }
                }
            }
            for (PageSetting setting : PAGE_SETTINGS) {
                String key = dotted + setting.name();
                // 每一项都读一下：读不到的环境变量名字的提示靠「这一回读过哪些配置」来找它想写的是哪一项
                String value = raw(key);
                ConfigurationProperty read = propertySpringBootReads(key);
                if (read != null) {
                    found.put(setting.normalisedName(),
                            new Configured(setting.normalisedName(), spellingOf(read, key), value, false));
                }
            }
            return found;
        }

        /**
         * 名字是列表的一项（{@code knife4j.setting.enable-search[0]}）而列表上面的名字是一个界面设置项时，返回那个设置项
         * （规范化后的），否则返回 null。
         */
        private static String settingWrittenAsAList(String name, String dotted, String variable) {
            int bracket = name.indexOf('[');
            if (bracket <= 0) {
                return null;
            }
            String base = settingName(name.substring(0, bracket), dotted, variable);
            return base != null && PAGE_SETTINGS_BY_NAME.containsKey(base) ? base : null;
        }

        /**
         * Spring Boot 绑定配置时读带点的 {@code key} 读到的那一处（值是写在那里的原样，占位符没有解析）；哪里都没写时为 null。
         * 直接问它绑定用的那一套（{@link ConfigurationPropertySources#get(Environment)}）：值里的占位符、环境变量的名字怎么对
         * 带点的写法，都是它说了算，答案里带着读到的那个名字。不按属性源的顺序、候选名字的规则在这里自己找一遍：细节多，
         * 照着写容易差一点。
         */
        private ConfigurationProperty propertySpringBootReads(String key) {
            ConfigurationPropertyName name = ConfigurationPropertyName.of(key);
            for (ConfigurationPropertySource source : ConfigurationPropertySources.get(userConfiguration)) {
                ConfigurationProperty read = source.getConfigurationProperty(name);
                if (read != null) {
                    return read;
                }
            }
            return null;
        }

        /** Spring Boot 读到的那一处写法的名字：环境变量的写法（{@code Knife4j_Setting_EnableSearch}）、camelCase、带点的。 */
        private static String spellingOf(ConfigurationProperty read, String key) {
            return read.getOrigin() instanceof PropertySourceOrigin from ? from.getPropertyName() : key;
        }

        /** 是界面设置的键时返回规范化后的设置项名，否则返回 null。{@code variable} 是环境变量写法的前缀，不认时为 null。 */
        private static String settingName(String key, String dotted, String variable) {
            String suffix = null;
            if (key.length() > dotted.length() && key.regionMatches(true, 0, dotted, 0, dotted.length())) {
                suffix = key.substring(dotted.length());
            } else if (variable != null && key.length() > variable.length()
                    && key.regionMatches(true, 0, variable, 0, variable.length())) {
                suffix = key.substring(variable.length());
            }
            return suffix == null ? null : normalise(suffix);
        }

        // ---------- 生产屏蔽、Basic 认证保护的地址 ----------

        /** 一个请求地址在不在 knife4j 的规则（写死的那些加上 {@code extra}）保护范围内。地址和 knife4j 比的时候一样：不带重复的斜杠。 */
        private static boolean coveredByKnife4j(String requestUri, List<Pattern> extra) {
            String path = requestUri.replaceAll("/+", "/");
            return KNIFE4J_URL_RULES.stream().anyMatch(rule -> rule.matcher(path).matches())
                    || extra.stream().anyMatch(rule -> rule.matcher(path).matches());
        }

        /** knife4j.basic.include 里的自定义规则；读不出来或写错了的跳过（knife4j 绑定自己的属性时会报出来）。 */
        private List<Pattern> basicAuthIncludeRules() {
            List<String> rules;
            try {
                rules = Binder.get(userConfiguration)
                        .bind(KNIFE4J_BASIC_INCLUDE, Bindable.listOf(String.class))
                        .orElse(List.of());
            } catch (RuntimeException ignored) {
                return List.of();
            }
            return rules.stream().map(rule -> {
                try {
                    return Pattern.compile(rule, Pattern.CASE_INSENSITIVE);
                } catch (PatternSyntaxException invalid) {
                    return null;
                }
            }).filter(pattern -> pattern != null).toList();
        }
    }
}
