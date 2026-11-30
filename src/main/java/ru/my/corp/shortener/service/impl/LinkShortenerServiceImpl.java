package ru.my.corp.shortener.service.impl;

import lombok.RequiredArgsConstructor;
import ru.my.corp.shortener.config.AppConfig;
import ru.my.corp.shortener.model.ShortLink;
import ru.my.corp.shortener.repository.LinkRepository;
import ru.my.corp.shortener.service.api.BrowserLauncher;
import ru.my.corp.shortener.service.api.CodeGenerator;
import ru.my.corp.shortener.service.api.LinkShortenerService;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Реализация сервиса сокращения ссылок с контролем лимитов переходов, TTL и прав доступа по UUID.
 */
@RequiredArgsConstructor
public class LinkShortenerServiceImpl implements LinkShortenerService {

    /**
     * Максимальное количество попыток генерации уникального кода при коллизии.
     */
    private static final int MAX_GENERATION_ATTEMPTS = 100;

    private final LinkRepository linkRepository;
    private final CodeGenerator codeGenerator;
    private final BrowserLauncher browserLauncher;
    private final AppConfig appConfig;
    private final Clock clock;

    @Override
    public ShortLink createShortLink(String originalUrl, UUID ownerUuid, Integer maxClicks) {
        String normalizedUrl = validateAndNormalizeUrl(originalUrl);
        UUID effectiveOwner = (ownerUuid != null) ? ownerUuid : UUID.randomUUID();
        int effectiveMaxClicks = (maxClicks != null) ? maxClicks : appConfig.getDefaultMaxClicks();

        if (effectiveMaxClicks <= 0) {
            throw new IllegalArgumentException("Лимит переходов должен быть больше нуля.");
        }

        Instant now = Instant.now(clock);
        Instant expiresAt = now.plusSeconds(appConfig.getDefaultTtlSeconds());

        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            String code = codeGenerator.generate(appConfig.getCodeLength());
            ShortLink link = new ShortLink(code, normalizedUrl, effectiveOwner, effectiveMaxClicks, now, expiresAt);
            if (linkRepository.saveIfAbsent(link)) {
                return link;
            }
        }

        throw new IllegalStateException("Не удалось сгенерировать уникальный код ссылки. Попробуйте повторить запрос.");
    }

    @Override
    public String redirect(String shortUrlOrCode) {
        String code = extractCode(shortUrlOrCode);
        ShortLink link = linkRepository.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("Ссылка '" + shortUrlOrCode + "' не найдена или была удалена."));

        Instant now = Instant.now(clock);

        // 1. Проверка времени жизни (TTL) с немедленным удалением протухшей ссылки
        if (link.isExpired(now)) {
            linkRepository.deleteByCode(code);
            throw new IllegalStateException(
                    "Срок действия ссылки '" + buildFullShortUrl(code) + "' истек. Ссылка автоматически удалена."
            );
        }

        // 2. Атомарная проверка и увеличение счетчика переходов
        if (!link.tryIncrementClicks()) {
            throw new IllegalStateException(
                    "Лимит переходов (" + link.getMaxClicks() + ") по ссылке '" + buildFullShortUrl(code) + "' исчерпан. Переход заблокирован."
            );
        }

        // 3. Открытие исходного ресурса в браузере
        browserLauncher.open(URI.create(link.getOriginalUrl()));

        int remaining = link.getRemainingClicks();
        String baseMsg = "Переход выполнен на: " + link.getOriginalUrl()
                + " (осталось переходов: " + remaining + " из " + link.getMaxClicks() + ").";

        if (remaining == 0) {
            return baseMsg + "\n[УВЕДОМЛЕНИЕ] Лимит переходов по этой ссылке исчерпан! Следующие попытки будут заблокированы.";
        }
        return baseMsg;
    }

    @Override
    public List<ShortLink> getUserLinks(UUID ownerUuid) {
        if (ownerUuid == null) {
            return List.of();
        }
        // Перед возвратом списка очищаем протухшие ссылки
        purgeExpiredLinks();
        return linkRepository.findAllByOwner(ownerUuid);
    }

    @Override
    public void updateClickLimit(String shortUrlOrCode, UUID ownerUuid, int newMaxClicks) {
        ShortLink link = getOwnedLink(shortUrlOrCode, ownerUuid);
        link.updateMaxClicks(newMaxClicks);
    }

    @Override
    public void deleteLink(String shortUrlOrCode, UUID ownerUuid) {
        ShortLink link = getOwnedLink(shortUrlOrCode, ownerUuid);
        linkRepository.deleteByCode(link.getShortCode());
    }

    @Override
    public List<String> purgeExpiredLinks() {
        Instant now = Instant.now(clock);
        List<ShortLink> expired = linkRepository.deleteExpired(now);
        return expired.stream()
                .map(link -> "[УВЕДОМЛЕНИЕ] Срок действия ссылки '" + buildFullShortUrl(link.getShortCode())
                        + "' (владелец: " + link.getOwnerUuid() + ") истек. Ссылка удалена.")
                .collect(Collectors.toList());
    }

    @Override
    public String buildFullShortUrl(String shortCode) {
        return appConfig.getBaseUrl() + shortCode;
    }

    /**
     * Поиск ссылки и проверка прав владения по UUID.
     */
    private ShortLink getOwnedLink(String shortUrlOrCode, UUID ownerUuid) {
        if (ownerUuid == null) {
            throw new SecurityException("Доступ запрещен: не указан UUID пользователя.");
        }
        String code = extractCode(shortUrlOrCode);
        ShortLink link = linkRepository.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("Ссылка '" + shortUrlOrCode + "' не найдена."));

        if (link.isExpired(Instant.now(clock))) {
            linkRepository.deleteByCode(code);
            throw new IllegalStateException("Срок действия ссылки истек, она была удалена.");
        }

        if (!link.getOwnerUuid().equals(ownerUuid)) {
            throw new SecurityException("Доступ запрещен: вы не являетесь владельцем ссылки '" + buildFullShortUrl(code) + "'.");
        }
        return link;
    }

    /**
     * Извлечение короткого кода из полной ссылки (например, "clck.ru/3DZHeG" -> "3DZHeG") или сырого кода.
     */
    private String extractCode(String shortUrlOrCode) {
        if (shortUrlOrCode == null || shortUrlOrCode.isBlank()) {
            throw new IllegalArgumentException("Необходимо указать короткую ссылку или её код.");
        }
        String trimmed = shortUrlOrCode.trim();
        String baseUrl = appConfig.getBaseUrl();

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed = trimmed.replaceFirst("^https?://", "");
        }
        if (trimmed.startsWith(baseUrl)) {
            trimmed = trimmed.substring(baseUrl.length());
        } else if (trimmed.contains("/")) {
            trimmed = trimmed.substring(trimmed.lastIndexOf('/') + 1);
        }

        if (trimmed.isBlank()) {
            throw new IllegalArgumentException("Некорректный формат короткой ссылки.");
        }
        return trimmed;
    }

    /**
     * Валидация корректности URL (протокол http/https и наличие хоста).
     */
    private String validateAndNormalizeUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("URL не может быть пустым.");
        }
        String trimmed = rawUrl.trim();
        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new IllegalArgumentException("URL должен начинаться с http:// или https://");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new IllegalArgumentException("URL должен содержать корректное доменное имя (хост).");
            }
            return uri.toString();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Некорректный формат URL: " + e.getMessage());
        }
    }
}
