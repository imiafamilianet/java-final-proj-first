package ru.my.corp.shortener;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.my.corp.shortener.config.AppConfig;
import ru.my.corp.shortener.service.impl.Base62CodeGenerator;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для {@link AppConfig}.
 */
class AppConfigTest {

    @Test
    @DisplayName("Успешная загрузка параметров из application.yaml")
    void shouldLoadConfigFromYaml() {
        AppConfig config = AppConfig.loadFromResource("application.yaml");

        assertAll(
            () -> assertNotNull(config),
            () -> assertEquals("clck.ru/", config.getBaseUrl()),
            () -> assertEquals(6, config.getCodeLength()),
            () -> assertEquals(86400L, config.getDefaultTtlSeconds()),
            () -> assertEquals(10L, config.getCleanupIntervalSeconds()),
            () -> assertEquals(10, config.getDefaultMaxClicks())
        );
    }

    @Test
    @DisplayName("Автоматическое добавление слеша в конце baseUrl, если он не указан")
    void shouldAppendTrailingSlashToBaseUrl() {
        assertEquals("clck.ru/", new AppConfig("clck.ru", 6, 3600, 10, 5)
            .getBaseUrl());
    }

    @Test
    @DisplayName("Выброс исключения при некорректных значениях параметров конфигурации")
    void shouldThrowExceptionOnInvalidConfigParameters() {
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> new AppConfig("", 6, 3600, 10, 5)),
            () -> assertThrows(IllegalArgumentException.class, () -> new AppConfig("clck.ru/", 2, 3600, 10, 5)),
            () -> assertThrows(IllegalArgumentException.class, () -> new AppConfig("clck.ru/", 6, 0, 10, 5)),
            () -> assertThrows(IllegalArgumentException.class, () -> new AppConfig("clck.ru/", 6, 3600, -1, 5)),
            () -> assertThrows(IllegalArgumentException.class, () -> new AppConfig("clck.ru/", 6, 3600, 10, 0))
        );
    }
}
