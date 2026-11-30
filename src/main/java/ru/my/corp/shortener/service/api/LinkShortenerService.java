package ru.my.corp.shortener.service.api;

import ru.my.corp.shortener.model.ShortLink;

import java.util.List;
import java.util.UUID;

/**
 * Основной сервис сокращения ссылок и управления их жизненным циклом.
 */
public interface LinkShortenerService {

    /**
     * Создание новой уникальной короткой ссылки.
     *
     * @param originalUrl исходный длинный URL
     * @param ownerUuid   UUID пользователя-владельца (если null, генерируется новый)
     * @param maxClicks   лимит переходов (если null, используется значение из конфигурации)
     * @return созданный объект {@link ShortLink}
     */
    ShortLink createShortLink(String originalUrl, UUID ownerUuid, Integer maxClicks);

    /**
     * Переход по короткой ссылке (или её коду) с открытием в браузере.
     *
     * @param shortUrlOrCode полная короткая ссылка (например, "clck.ru/3DZHeG") или код ("3DZHeG")
     * @return информационное сообщение о результате перехода
     */
    String redirect(String shortUrlOrCode);

    /**
     * Получение всех активных ссылок указанного пользователя.
     *
     * @param ownerUuid UUID пользователя
     * @return список активных ссылок пользователя
     */
    List<ShortLink> getUserLinks(UUID ownerUuid);

    /**
     * Изменение максимального лимита переходов для ссылки (доступно только владельцу).
     *
     * @param shortUrlOrCode короткая ссылка или её код
     * @param ownerUuid      UUID пользователя, запрашивающего изменение
     * @param newMaxClicks   новое значение максимального лимита переходов
     */
    void updateClickLimit(String shortUrlOrCode, UUID ownerUuid, int newMaxClicks);

    /**
     * Удаление ссылки (доступно только владельцу).
     *
     * @param shortUrlOrCode короткая ссылка или её код
     * @param ownerUuid      UUID пользователя, запрашивающего удаление
     */
    void deleteLink(String shortUrlOrCode, UUID ownerUuid);

    /**
     * Принудительная очистка всех ссылок с истекшим сроком действия (TTL).
     *
     * @return список уведомлений об удаленных ссылках
     */
    List<String> purgeExpiredLinks();

    /**
     * Формирование полной короткой ссылки с учетом базового префикса из конфигурации.
     *
     * @param shortCode короткий код
     * @return полная короткая ссылка (например, "clck.ru/3DZHeG")
     */
    String buildFullShortUrl(String shortCode);
}
