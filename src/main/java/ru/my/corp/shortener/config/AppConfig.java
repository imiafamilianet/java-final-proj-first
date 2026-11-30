package ru.my.corp.shortener.config;

import lombok.Getter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Конфигурация приложения, загружаемая из внешнего файла application.yaml.
 */
@Getter
public class AppConfig {

    /**
     * Базовый префикс короткой ссылки (например, "clck.ru/").
     */
    private final String baseUrl;

    /**
     * Длина генерируемого короткого кода.
     */
    private final int codeLength;

    /**
     * Время жизни ссылки по умолчанию в секундах.
     */
    private final long defaultTtlSeconds;

    /**
     * Интервал запуска фоновой очистки протухших ссылок в секундах.
     */
    private final long cleanupIntervalSeconds;

    /**
     * Максимальное количество переходов по умолчанию.
     */
    private final int defaultMaxClicks;

    /**
     * Создание конфигурации с явным указанием всех параметров.
     *
     * @param baseUrl                базовый префикс короткой ссылки
     * @param codeLength             длина короткого кода
     * @param defaultTtlSeconds      время жизни ссылки в секундах
     * @param cleanupIntervalSeconds интервал очистки протухших ссылок в секундах
     * @param defaultMaxClicks       лимит переходов по умолчанию
     */
    public AppConfig(
            String baseUrl,
            int codeLength,
            long defaultTtlSeconds,
            long cleanupIntervalSeconds,
            int defaultMaxClicks
    ) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("Базовый URL не может быть пустым.");
        }
        if (codeLength < 4 || codeLength > 32) {
            throw new IllegalArgumentException("Длина кода должна быть в диапазоне от 4 до 32 символов.");
        }
        if (defaultTtlSeconds <= 0) {
            throw new IllegalArgumentException("Время жизни ссылки (TTL) должно быть больше нуля.");
        }
        if (cleanupIntervalSeconds <= 0) {
            throw new IllegalArgumentException("Интервал очистки должен быть больше нуля.");
        }
        if (defaultMaxClicks <= 0) {
            throw new IllegalArgumentException("Лимит переходов по умолчанию должен быть больше нуля.");
        }
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.codeLength = codeLength;
        this.defaultTtlSeconds = defaultTtlSeconds;
        this.cleanupIntervalSeconds = cleanupIntervalSeconds;
        this.defaultMaxClicks = defaultMaxClicks;
    }

    /**
     * Загрузка конфигурации из YAML-файла в classpath (resources) в кодировке UTF-8.
     *
     * @param resourceName имя файла конфигурации (например, "application.yaml")
     * @return инициализированный экземпляр {@link AppConfig}
     */
    public static AppConfig loadFromResource(String resourceName) {
        Map<String, String> yamlValues = new HashMap<>();

        try (InputStream is = AppConfig.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (is == null) {
                throw new IllegalStateException("Файл конфигурации не найден в ресурсах: " + resourceName);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.endsWith(":")) {
                        continue;
                    }
                    int colonIndex = trimmed.indexOf(':');
                    if (colonIndex > 0) {
                        String key = trimmed.substring(0, colonIndex).trim();
                        String value = trimmed.substring(colonIndex + 1).trim();
                        if ((value.startsWith("\"") && value.endsWith("\""))
                                || (value.startsWith("'") && value.endsWith("'"))) {
                            value = value.substring(1, value.length() - 1);
                        }
                        yamlValues.put(key, value);
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Ошибка чтения файла конфигурации: " + e.getMessage(), e);
        }

        String baseUrl = yamlValues.getOrDefault("base-url", "clck.ru/");
        int codeLength = Integer.parseInt(yamlValues.getOrDefault("code-length", "6"));
        long ttlSeconds = Long.parseLong(yamlValues.getOrDefault("default-ttl-seconds", "86400"));
        long cleanupSeconds = Long.parseLong(yamlValues.getOrDefault("cleanup-interval-seconds", "10"));
        int defaultMaxClicks = Integer.parseInt(yamlValues.getOrDefault("default-max-clicks", "10"));

        return new AppConfig(baseUrl, codeLength, ttlSeconds, cleanupSeconds, defaultMaxClicks);
    }
}
