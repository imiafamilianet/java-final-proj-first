package ru.my.corp.shortener.model;

import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

/**
 * Модель сокращенной ссылки с контролем лимита переходов и времени жизни.
 */
@Getter
public class ShortLink {

    /**
     * Уникальный короткий код ссылки (например, "3DZHeG").
     */
    private final String shortCode;

    /**
     * Исходный длинный URL для перенаправления.
     */
    private final String originalUrl;

    /**
     * Уникальный идентификатор пользователя-создателя ссылки.
     */
    private final UUID ownerUuid;

    /**
     * Дата и время создания ссылки.
     */
    private final Instant createdAt;

    /**
     * Дата и время истечения срока действия ссылки.
     */
    private final Instant expiresAt;

    /**
     * Максимально разрешенное количество переходов по ссылке.
     */
    private int maxClicks;

    /**
     * Текущее количество совершенных переходов по ссылке.
     */
    private int currentClicks;

    /**
     * Создание новой короткой ссылки.
     *
     * @param shortCode   уникальный короткий код
     * @param originalUrl исходный длинный URL
     * @param ownerUuid   UUID владельца ссылки
     * @param maxClicks   максимальный лимит переходов
     * @param createdAt   момент создания ссылки
     * @param expiresAt   момент истечения срока действия ссылки
     */
    public ShortLink(
            String shortCode,
            String originalUrl,
            UUID ownerUuid,
            int maxClicks,
            Instant createdAt,
            Instant expiresAt
    ) {
        if (shortCode == null || shortCode.isBlank()) {
            throw new IllegalArgumentException("Короткий код не может быть пустым.");
        }
        if (originalUrl == null || originalUrl.isBlank()) {
            throw new IllegalArgumentException("Исходный URL не может быть пустым.");
        }
        if (ownerUuid == null) {
            throw new IllegalArgumentException("UUID владельца обязателен.");
        }
        if (maxClicks <= 0) {
            throw new IllegalArgumentException("Лимит переходов должен быть больше нуля.");
        }
        if (createdAt == null || expiresAt == null || !expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("Некорректный интервал времени жизни ссылки.");
        }

        this.shortCode = shortCode;
        this.originalUrl = originalUrl;
        this.ownerUuid = ownerUuid;
        this.maxClicks = maxClicks;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.currentClicks = 0;
    }

    /**
     * Проверка, истек ли срок жизни ссылки относительно указанного момента времени.
     *
     * @param now текущий момент времени
     * @return true, если срок действия ссылки истек, иначе false
     */
    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /**
     * Проверка, исчерпан ли лимит переходов по ссылке.
     *
     * @return true, если количество переходов достигло максимума, иначе false
     */
    public synchronized boolean isClickLimitReached() {
        return currentClicks >= maxClicks;
    }

    /**
     * Атомарная попытка зафиксировать переход по ссылке.
     *
     * @return true, если переход разрешен и счетчик увеличен, иначе false (лимит исчерпан)
     */
    public synchronized boolean tryIncrementClicks() {
        if (currentClicks >= maxClicks) {
            return false;
        }
        currentClicks++;
        return true;
    }

    /**
     * Обновление максимального лимита переходов для ссылки.
     *
     * @param newMaxClicks новое значение максимального лимита
     * @throws IllegalArgumentException если новый лимит меньше или равен нулю, либо меньше уже совершенных переходов
     */
    public synchronized void updateMaxClicks(int newMaxClicks) {
        if (newMaxClicks <= 0) {
            throw new IllegalArgumentException("Новый лимит переходов должен быть больше нуля.");
        }
        if (newMaxClicks < currentClicks) {
            throw new IllegalArgumentException(
                    "Новый лимит (" + newMaxClicks + ") не может быть меньше уже совершенных переходов (" + currentClicks + ")."
            );
        }
        this.maxClicks = newMaxClicks;
    }

    /**
     * Получение количества оставшихся доступных переходов.
     *
     * @return остаток переходов
     */
    public synchronized int getRemainingClicks() {
        return Math.max(0, maxClicks - currentClicks);
    }
}
