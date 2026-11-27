package com.finora.banking.infrastructure.config;

import java.util.List;
import java.util.Locale;
import java.math.BigDecimal;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

@Configuration(proxyBeanMethods = false)
public class WebConfiguration {

    @Bean
    Jackson2ObjectMapperBuilderCustomizer strictFinancialJson() {
        return builder -> builder.postConfigurer(mapper -> {
            mapper.coercionConfigFor(BigDecimal.class).setCoercion(CoercionInputShape.String, CoercionAction.Fail);
            mapper.coercionConfigFor(Long.class).setCoercion(CoercionInputShape.String, CoercionAction.Fail);
        });
    }

    @Bean
    LocaleResolver localeResolver() {
        var resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(List.of(Locale.forLanguageTag("pt-BR"), Locale.ENGLISH));
        resolver.setDefaultLocale(Locale.forLanguageTag("pt-BR"));
        return resolver;
    }

    @Bean
    LocalValidatorFactoryBean validator(MessageSource messages) {
        var validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messages);
        return validator;
    }
}
