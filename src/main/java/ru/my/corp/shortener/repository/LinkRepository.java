package ru.my.corp.shortener.repository;

import ru.my.corp.shortener.model.ShortLink;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Контракт хранилища сокращенных ссылок.
 */
public interface LinkRepository {

    /**
     * Сохранение новой ссылки в хранилище.
     *
     * @param link объект короткой ссылки
     * @return true, если ссылка успешно сохранена, false, если такой короткий код уже занят
     */
    boolean saveIfAbsent(ShortLink link);

    /**
     * Поиск ссылки по её уникальному короткому коду.
     *
     * @param shortCode короткий код ссылки
     * @return {@link Optional} со ссылкой или пустой {@link Optional}
     */
    Optional<ShortLink> findByCode(String shortCode);

    /**
     * Получение всех ссылок, принадлежащих конкретному пользователю.
     *
     * @param ownerUuid UUID владельца ссылок
     * @return список ссылок пользователя
     */
    List<ShortLink> findAllByOwner(UUID ownerUuid);

    /**
     * Удаление ссылки по её короткому коду.
     *
     * @param shortCode короткий код ссылки
     * @return true, если ссылка была найдена и удалена, иначе false
     */
    boolean deleteByCode(String shortCode);

    /**
     * Удаление всех ссылок, срок действия которых истек к указанному моменту времени.
     *
     * @param now текущий момент времени
     * @return список удаленных протухших ссылок (для формирования уведомлений)
     */
    List<ShortLink> deleteExpired(Instant now);
}
