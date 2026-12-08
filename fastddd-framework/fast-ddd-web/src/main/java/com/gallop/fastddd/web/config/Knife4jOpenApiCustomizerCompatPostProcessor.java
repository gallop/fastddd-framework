package com.gallop.fastddd.web.config;

import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.PriorityOrdered;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;

/**
 * 把 knife4j 4.5.0 自己的 {@link Knife4jOpenApiCustomizer} 换成能在 springdoc 2.8 下运行的
 * {@link Knife4jOpenApiCustomizerCompat}。
 *
 * <p>只在 knife4j 的实现确实跑不通时才介入。knife4j 4.5.0 是按 springdoc 2.3 编译的，它把
 * {@code SpringDocConfigProperties.getGroupConfigs()} 链接成返回 {@code List} 的方法；类路径上的 springdoc
 * 仍然返回 {@code List} 时 knife4j 自己能跑，这里什么都不做，也不去看它的类。
 *
 * <p>介入时只看 Bean 初始化之后的运行时类型，所以不管这个 Bean 是从哪里注册进来的（开了
 * {@code knife4j.enable} 的 starter 自动配置或 {@code @EnableKnife4j}、应用自己写的 {@code @Bean}），都会被替换；
 * 应用自己写的子类运行时类型不是 knife4j 那个类，不动。
 *
 * <p>顺序排在最前面：要先于给 Bean 套代理的后处理器拿到原始对象，否则看到的运行时类型会是代理类，就不替换了。
 * 为此要同时做到两点：实现 {@link PriorityOrdered}，并且声明它的 {@code @Bean} 方法直接返回本类型。
 * Spring 是按 Bean 的声明类型给后处理器分组的：只声明成 {@code BeanPostProcessor} 的话会落到最后一组，
 * 那一组不排序、按注册顺序执行，排在应用自己的配置之后；AOP 的自动代理创建器在中间那一组（{@code Ordered}）。
 *
 * <p>替换用的两份配置从被替换的对象里读：knife4j 把它们放在字段里、没有读取方法，而在应用自己声明 Bean、
 * 又没开 {@code knife4j.enable} 的时候，容器里并没有这两个 Bean 可取。
 *
 * @author gallop
 * @since 2026-12-06
 */
public final class Knife4jOpenApiCustomizerCompatPostProcessor implements BeanPostProcessor, PriorityOrdered {

    /** 兼容层所依据的 knife4j 版本。 */
    static final String KNIFE4J_VERSION = "4.5.0";

    /** 关掉兼容层的配置项。 */
    static final String COMPATIBILITY_LAYER_PROPERTY = "fastddd.web.knife4j.compatibility-layer";

    private final boolean knife4jOriginalIsBroken;

    private final Field knife4jProperties;

    private final Field springDocConfigProperties;

    public Knife4jOpenApiCustomizerCompatPostProcessor() {
        this(knife4jOriginalIsBroken(SpringDocConfigProperties.class));
    }

    /** {@code knife4jOriginalIsBroken} 为 false 时什么都不替换，也不去看 knife4j 的类。 */
    Knife4jOpenApiCustomizerCompatPostProcessor(boolean knife4jOriginalIsBroken) {
        this.knife4jOriginalIsBroken = knife4jOriginalIsBroken;
        if (knife4jOriginalIsBroken) {
            Field[] fields = configurationFieldsOf(Knife4jOpenApiCustomizer.class);
            this.knife4jProperties = fields[0];
            this.springDocConfigProperties = fields[1];
        } else {
            this.knife4jProperties = null;
            this.springDocConfigProperties = null;
        }
    }

    /**
     * knife4j 的实现依赖 {@code getGroupConfigs()} 返回 {@code List}：返回类型不是 {@code List}（或者没有这个方法）时，
     * 它一调用 {@code customise} 就会抛 {@code NoSuchMethodError}。
     */
    static boolean knife4jOriginalIsBroken(Class<?> springDocConfigProperties) {
        try {
            Method groupConfigs = springDocConfigProperties.getMethod("getGroupConfigs");
            return groupConfigs.getReturnType() != List.class;
        } catch (NoSuchMethodException e) {
            return true;
        }
    }

    @Override
    public int getOrder() {
        return PriorityOrdered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (!knife4jOriginalIsBroken || bean.getClass() != Knife4jOpenApiCustomizer.class) {
            return bean;
        }
        return new Knife4jOpenApiCustomizerCompat(
                (Knife4jProperties) read(knife4jProperties, bean),
                (SpringDocConfigProperties) read(springDocConfigProperties, bean));
    }

    private static Object read(Field field, Object bean) {
        try {
            return field.get(bean);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot read " + field, e);
        }
    }

    /** {@code knife4jCustomizer} 里存放两份配置的那两个字段：先是 knife4j 的，再是 springdoc 的。 */
    static Field[] configurationFieldsOf(Class<?> knife4jCustomizer) {
        try {
            return new Field[] {
                instanceFieldOf(knife4jCustomizer, Knife4jProperties.class),
                instanceFieldOf(knife4jCustomizer, SpringDocConfigProperties.class)
            };
        } catch (IllegalStateException e) {
            throw new IllegalStateException(
                    "FastDDD 的 knife4j 兼容层找不到 " + knife4jCustomizer.getName()
                            + " 里存放配置的字段，没法把 knife4j 自己的 Knife4jOpenApiCustomizer 换成兼容 springdoc 的实现。"
                            + "兼容层是按 knife4j " + KNIFE4J_VERSION + " 写的，请把 knife4j 固定在这个版本；"
                            + "如果类路径上的 knife4j 已经能在当前的 springdoc 版本下正常工作，可以把 "
                            + COMPATIBILITY_LAYER_PROPERTY + "=false 关掉兼容层。（" + e.getMessage() + "）",
                    e);
        }
    }

    /** 取出 {@code type} 里类型为 {@code fieldType} 的那一个非静态字段；找不到或不止一个就报错。 */
    static Field instanceFieldOf(Class<?> type, Class<?> fieldType) {
        List<Field> matches = Arrays.stream(type.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()) && field.getType() == fieldType)
                .toList();
        if (matches.size() != 1) {
            throw new IllegalStateException("Expected exactly one field of type " + fieldType.getName() + " in "
                    + type.getName() + " but found " + matches.size());
        }
        Field field = matches.get(0);
        field.setAccessible(true);
        return field;
    }
}
