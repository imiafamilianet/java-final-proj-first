
package ru.my.corp.shortener;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.my.corp.shortener.config.AppConfig;
import ru.my.corp.shortener.model.ShortLink;
import ru.my.corp.shortener.repository.InMemoryLinkRepository;
import ru.my.corp.shortener.repository.LinkRepository;
import ru.my.corp.shortener.service.api.BrowserLauncher;
import ru.my.corp.shortener.service.api.CodeGenerator;
import ru.my.corp.shortener.service.api.LinkShortenerService;
import ru.my.corp.shortener.service.impl.Base62CodeGenerator;
import ru.my.corp.shortener.service.impl.LinkShortenerServiceImpl;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для {@link LinkShortenerServiceImpl}.
 */
class LinkShortenerServiceTest {

    private LinkRepository repository;
    private CodeGenerator codeGenerator;
    private List<URI> openedUris;
    private BrowserLauncher mockBrowserLauncher;
    private AppConfig appConfig;
    private MutableClock mutableClock;
    private LinkShortenerService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryLinkRepository();
        codeGenerator = new Base62CodeGenerator();
        openedUris = new ArrayList<>();
        // Заглушка браузера: вместо открытия окна запоминаем URI в список
        mockBrowserLauncher = openedUris::add;
        appConfig = new AppConfig("clck.ru/", 6, 3600, 10, 5);
        mutableClock = new MutableClock(Instant.parse("2026-11-29T12:00:00Z"));
        service = new LinkShortenerServiceImpl(repository, codeGenerator, mockBrowserLauncher, appConfig, mutableClock);
    }

    @Test
    @DisplayName("1. Автоматическая генерация UUID при создании первой ссылки")
    void shouldGenerateUuidWhenOwnerIsNull() {
        ShortLink link = service.createShortLink("https://baeldung.com", null, 3);

        assertNotNull(link.getOwnerUuid(), "UUID пользователя должен сгенерироваться автоматически");
        assertEquals(6, link.getShortCode().length());
        assertEquals(3, link.getMaxClicks());
    }

    @Test
    @DisplayName("2. Разные пользователи получают уникальные короткие ссылки на один и тот же URL")
    void shouldGenerateUniqueShortLinksForDifferentUsers() {
        String sameUrl = "https://baeldung.com";
        UUID user1 = UUID.randomUUID();
        UUID user2 = UUID.randomUUID();

        ShortLink link1 = service.createShortLink(sameUrl, user1, 5);
        ShortLink link2 = service.createShortLink(sameUrl, user2, 5);

        assertNotEquals(link1.getShortCode(), link2.getShortCode(), "Короткие коды для разных пользователей должны отличаться");
        assertEquals(user1, link1.getOwnerUuid());
        assertEquals(user2, link2.getOwnerUuid());
    }

    @Test
    @DisplayName("3. Мультипользовательский режим: один пользователь может иметь несколько ссылок, изолированных от других")
    void shouldIsolateLinksBetweenMultipleUsers() {
        UUID user1 = UUID.randomUUID();
        UUID user2 = UUID.randomUUID();

        service.createShortLink("https://example.com", user1, 5);
        service.createShortLink("https://example.com", user1, 5);
        service.createShortLink("https://example.com", user2, 5);

        assertEquals(2, service.getUserLinks(user1).size());
        assertEquals(1, service.getUserLinks(user2).size());
    }

    @Test
    @DisplayName("4. Успешный редирект в браузер по полной короткой ссылке и по коду")
    void shouldRedirectAndOpenBrowser() {
        ShortLink link = service.createShortLink("https://stackoverflow.com", UUID.randomUUID(), 5);
        String fullUrl = service.buildFullShortUrl(link.getShortCode());

        service.redirect(fullUrl);
        service.redirect(link.getShortCode());

        assertEquals(2, openedUris.size());
        assertEquals(URI.create("https://stackoverflow.com"), openedUris.get(0));
        assertEquals(2, link.getCurrentClicks());
    }

    @Test
    @DisplayName("5. Блокировка ссылки и уведомление при исчерпании лимита переходов")
    void shouldBlockRedirectWhenClickLimitReached() {
        ShortLink link = service.createShortLink("https://example.com", UUID.randomUUID(), 2);
        String fullUrl = service.buildFullShortUrl(link.getShortCode());

        String firstMsg = service.redirect(fullUrl);
        assertFalse(firstMsg.contains("исчерпан"));

        String secondMsg = service.redirect(fullUrl);
        assertTrue(secondMsg.contains("УВЕДОМЛЕНИЕ"), "На последнем допустимом переходе должно появиться уведомление");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.redirect(fullUrl));
        assertTrue(ex.getMessage().contains("исчерпан"));
        assertEquals(2, openedUris.size(), "Третий переход не должен открывать браузер");
    }

    @Test
    @DisplayName("6. Автоматическое удаление протухшей ссылки при попытке перехода после истечения TTL")
    void shouldDeleteAndBlockLinkWhenTtlExpiredOnRedirect() {
        ShortLink link = service.createShortLink("https://example.com", UUID.randomUUID(), 5);
        String fullUrl = service.buildFullShortUrl(link.getShortCode());

        // Перематываем время на 3601 секунду вперед (TTL = 3600 сек)
        mutableClock.advanceSeconds(3601);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.redirect(fullUrl));
        assertTrue(ex.getMessage().contains("истек"));
        assertTrue(repository.findByCode(link.getShortCode()).isEmpty(), "Протухшая ссылка должна быть удалена из хранилища");
    }

    @Test
    @DisplayName("7. Фоновая очистка purgeExpiredLinks удаляет только протухшие ссылки и возвращает уведомления")
    void shouldPurgeOnlyExpiredLinks() {
        UUID user = UUID.randomUUID();
        ShortLink oldLink = service.createShortLink("https://example.com", user, 5);

        // Прошло 2000 секунд (oldLink еще жива, осталось 1600 сек)
        mutableClock.advanceSeconds(2000);
        ShortLink freshLink = service.createShortLink("https://example.com", user, 5);

        // Прошло еще 1700 секунд (oldLink протухла: 3700 > 3600, freshLink жива: 1700 < 3600)
        mutableClock.advanceSeconds(1700);

        List<String> notifications = service.purgeExpiredLinks();

        assertEquals(1, notifications.size());
        assertTrue(notifications.get(0).contains(oldLink.getShortCode()));
        assertTrue(repository.findByCode(oldLink.getShortCode()).isEmpty());
        assertTrue(repository.findByCode(freshLink.getShortCode()).isPresent());
    }

    @Test
    @DisplayName("8. Владелец может изменить лимит переходов и продолжить использование ссылки")
    void shouldAllowOwnerToUpdateClickLimit() {
        UUID owner = UUID.randomUUID();
        ShortLink link = service.createShortLink("https://example.com", owner, 1);
        String fullUrl = service.buildFullShortUrl(link.getShortCode());

        service.redirect(fullUrl);
        assertThrows(IllegalStateException.class, () -> service.redirect(fullUrl));

        // Владелец увеличивает лимит до 3
        service.updateClickLimit(fullUrl, owner, 3);
        assertDoesNotThrow(() -> service.redirect(fullUrl));
        assertEquals(2, link.getCurrentClicks());
    }

    @Test
    @DisplayName("9. Запрет на изменение лимита или удаление ссылки чужим пользователем")
    void shouldForbidModificationAndDeletionByNonOwner() {
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        ShortLink link = service.createShortLink("https://example.com", owner, 5);
        String fullUrl = service.buildFullShortUrl(link.getShortCode());

        assertThrows(SecurityException.class, () -> service.updateClickLimit(fullUrl, stranger, 10));
        assertThrows(SecurityException.class, () -> service.deleteLink(fullUrl, stranger));
        assertTrue(repository.findByCode(link.getShortCode()).isPresent());
    }

    @Test
    @DisplayName("10. Владелец может успешно удалить свою ссылку")
    void shouldAllowOwnerToDeleteOwnLink() {
        UUID owner = UUID.randomUUID();
        ShortLink link = service.createShortLink("https://example.com", owner, 5);

        service.deleteLink(link.getShortCode(), owner);
        assertTrue(repository.findByCode(link.getShortCode()).isEmpty());
    }

    @Test
    @DisplayName("11. Валидация некорректных URL и граничных значений")
    void shouldValidateInvalidUrlsAndLimits() {
        UUID user = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () -> service.createShortLink("not-a-valid-url", user, 5));
        assertThrows(IllegalArgumentException.class, () -> service.createShortLink("ftp://://example.com", user, 5));
        assertThrows(IllegalArgumentException.class, () -> service.createShortLink("https://", user, 5));
        assertThrows(IllegalArgumentException.class, () -> service.createShortLink("https://example.com", user, 0));
    }

    /**
     * Вспомогательные управляемые часы для детерминированного тестирования TTL без Thread.sleep().
     */
    private static class MutableClock extends Clock {
        private Instant currentInstant;

        MutableClock(Instant initialInstant) {
            this.currentInstant = initialInstant;
        }

        void advanceSeconds(long seconds) {
            this.currentInstant = this.currentInstant.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }
    }
}
