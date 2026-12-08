package com.gallop.fastddd.web.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 框架对 knife4j 的配置（{@code fastddd.web.knife4j.*}）：knife4j 页面的开关、增强功能、生产屏蔽、
 * Basic 认证和界面设置。
 *
 * <p>knife4j 自己认的是 {@code knife4j.*}。两组配置是同一批设置的两种写法，规则是：
 * <ul>
 *   <li>只写一处就生效，写在哪一边都一样。</li>
 *   <li>两处都写且值相同，没有问题；两处写了不同的值，应用启动失败，提示里写出这两个 key。</li>
 *   <li>配了生产屏蔽、Basic 认证或界面设置中的任何一项，增强功能自动打开，不用再写 {@code enhance: true}。</li>
 *   <li>Basic 认证开着时必须有用户名和密码，否则应用启动失败（knife4j 在没有账号时会使用它内置的默认账号）。</li>
 *   <li>接口文档关着时这些都不启动（它们都依赖接口文档），启动日志里有警告写明哪些配置不起作用。</li>
 * </ul>
 *
 * <p>框架在启动时把这里的值折算成 {@code knife4j.*}，knife4j 和 springdoc 的条件装配看到的已经是折算后的值。
 * 所以这个对象里的默认值和实际行为一致：什么都不配置时增强是关的，界面设置是 knife4j 页面自己的默认值。
 *
 * <p>用 knife4j 自己的写法（{@code knife4j.basic.username}、{@code knife4j.setting.*}）配的账号和界面设置不反映在
 * 这个对象里。界面设置总开关（{@code setting.enable}）关着时，{@link Setting} 里的值不生效。
 *
 * <p>接口文档关着（{@code fastddd.web.openapi.enabled=false}）时增强功能不可能开着，{@link #isEnhance()}
 * 返回 {@code false}。
 *
 * <p>这个对象只在 knife4j 页面开着（{@code enabled=true}，默认）并且类路径上有 knife4j 时才注册。
 *
 * @author gallop
 * @since 2025-01-15
 */
@ConfigurationProperties(prefix = "fastddd.web.knife4j")
public class Knife4jProperties {

    /**
     * 是否启用 knife4j 页面（{@code /doc.html}）。关掉后 {@code /doc.html} 返回 404，接口文档和 swagger-ui 不受影响。
     */
    private boolean enabled = true;

    /**
     * 是否启用增强功能（knife4j 的 {@code knife4j.enable}）。界面设置、生产屏蔽、Basic 认证都要它。
     * 配了其中任何一项时会自动打开；默认关着。
     */
    private boolean enhance = false;

    /**
     * 是否在生产环境屏蔽接口文档（knife4j 的 {@code knife4j.production}）。开启后 {@code /doc.html}、
     * {@code /swagger-ui} 和 {@code /v3/api-docs} 下的地址只返回一句「没有权限」的提示，不再返回文档内容。
     * 接口文档地址不是默认值时，knife4j 的屏蔽保护不到它，这时应用启动失败。
     */
    private boolean production = false;

    /**
     * 文档的 Basic 认证。
     */
    private Basic basic = new Basic();

    /**
     * knife4j 页面的界面设置。
     */
    private Setting setting = new Setting();

    // Getters and Setters
    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnhance() {
        return enhance;
    }

    public void setEnhance(boolean enhance) {
        this.enhance = enhance;
    }

    public boolean isProduction() {
        return production;
    }

    public void setProduction(boolean production) {
        this.production = production;
    }

    public Basic getBasic() {
        return basic;
    }

    public void setBasic(Basic basic) {
        this.basic = basic;
    }

    public Setting getSetting() {
        return setting;
    }

    public void setSetting(Setting setting) {
        this.setting = setting;
    }

    /**
     * 文档的 Basic 认证配置（knife4j 的 {@code knife4j.basic.*}）。认证只覆盖 {@code /doc.html}、{@code /swagger-ui}
     * 和 {@code /v3/api-docs} 这几个默认地址，匹配规则可以用 {@code knife4j.basic.include} 追加。
     */
    public static class Basic {
        /**
         * 是否启用 Basic 认证。开启后必须有用户名和密码，否则应用启动失败。
         */
        private boolean enable = false;

        /**
         * 用户名。默认空：启用 Basic 认证时必须显式配置，框架不内置任何已知账号。
         */
        private String username = "";

        /**
         * 密码。默认空：启用 Basic 认证时必须显式配置，框架不内置任何已知账号。
         */
        private String password = "";

        public boolean isEnable() {
            return enable;
        }

        public void setEnable(boolean enable) {
            this.enable = enable;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    /**
     * knife4j 页面的界面设置（knife4j 的 {@code knife4j.setting.*}）。只在增强功能开启时生效。
     *
     * <p>这里的默认值是 knife4j 页面自己的默认值：不配置时页面是什么样，这里就是什么值。
     *
     * <p>配了哪项就只改哪项：没配的各项按 knife4j 页面的默认值生效。
     *
     * <p>这里只列出常用的几项。{@code fastddd.web.knife4j.setting.*} 下 knife4j 的其他设置项同样可以写，
     * 例如 {@code enable-version}、{@code enable-swagger-models}、{@code enable-home-custom} 和 {@code home-custom-path}，
     * 它们不反映在这个对象里。
     */
    public static class Setting {
        /**
         * 是否启用这一组界面设置。关掉后这一组不生效，也不和 {@code knife4j.setting.*} 比对。
         */
        private boolean enable = true;

        /**
         * 界面语言，默认 {@code zh-CN}；也可以写 {@code en-US}。
         * （写成 {@code knife4j.setting.language} 时 knife4j 自己认不出 {@code en-US}，只能写常量名 {@code EN}；
         * 写在这里框架会折算好。）
         */
        private String language = "zh-CN";

        /**
         * 是否显示搜索框，默认开启。
         */
        private boolean enableSearch = true;

        /**
         * 是否显示页脚，默认显示。
         */
        private boolean enableFooter = true;

        /**
         * 是否显示自定义页脚，默认关闭。开启后显示 {@link #footerCustomContent}。
         */
        private boolean enableFooterCustom = false;

        /**
         * 自定义页脚的内容，默认空。
         */
        private String footerCustomContent = "";

        /**
         * 调试时是否允许动态添加请求参数，默认关闭。
         */
        private boolean enableDynamicParameter = false;

        /**
         * 是否显示「调试」页签，默认显示。
         */
        private boolean enableDebug = true;

        /**
         * 是否显示「Open」页签（原始的 OpenAPI 数据），默认显示。
         */
        private boolean enableOpenApi = true;

        /**
         * 是否显示分组选择，默认显示。
         */
        private boolean enableGroup = true;

        public boolean isEnable() {
            return enable;
        }

        public void setEnable(boolean enable) {
            this.enable = enable;
        }

        public String getLanguage() {
            return language;
        }

        public void setLanguage(String language) {
            this.language = language;
        }

        public boolean isEnableSearch() {
            return enableSearch;
        }

        public void setEnableSearch(boolean enableSearch) {
            this.enableSearch = enableSearch;
        }

        public boolean isEnableFooter() {
            return enableFooter;
        }

        public void setEnableFooter(boolean enableFooter) {
            this.enableFooter = enableFooter;
        }

        public boolean isEnableFooterCustom() {
            return enableFooterCustom;
        }

        public void setEnableFooterCustom(boolean enableFooterCustom) {
            this.enableFooterCustom = enableFooterCustom;
        }

        public String getFooterCustomContent() {
            return footerCustomContent;
        }

        public void setFooterCustomContent(String footerCustomContent) {
            this.footerCustomContent = footerCustomContent;
        }

        public boolean isEnableDynamicParameter() {
            return enableDynamicParameter;
        }

        public void setEnableDynamicParameter(boolean enableDynamicParameter) {
            this.enableDynamicParameter = enableDynamicParameter;
        }

        public boolean isEnableDebug() {
            return enableDebug;
        }

        public void setEnableDebug(boolean enableDebug) {
            this.enableDebug = enableDebug;
        }

        public boolean isEnableOpenApi() {
            return enableOpenApi;
        }

        public void setEnableOpenApi(boolean enableOpenApi) {
            this.enableOpenApi = enableOpenApi;
        }

        public boolean isEnableGroup() {
            return enableGroup;
        }

        public void setEnableGroup(boolean enableGroup) {
            this.enableGroup = enableGroup;
        }
    }
}
