package ru.my.corp.shortener.repository;

import ru.my.corp.shortener.model.ShortLink;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Потокобезопасная реализация хранилища ссылок в оперативной памяти на основе {@link ConcurrentHashMap}.
 */
public class InMemoryLinkRepository implements LinkRepository {

    /**
     * Основное хранилище ссылок (ключ — короткий код, значение — объект ссылки).
     */
    private final ConcurrentHashMap<String, ShortLink> storage = new ConcurrentHashMap<>();

    @Override
    public boolean saveIfAbsent(ShortLink link) {
        if (link == null) {
            throw new IllegalArgumentException("Ссылка не может быть null.");
        }
        return storage.putIfAbsent(link.getShortCode(), link) == null;
    }

    @Override
    public Optional<ShortLink> findByCode(String shortCode) {
        if (shortCode == null || shortCode.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(storage.get(shortCode));
    }

    @Override
    public List<ShortLink> findAllByOwner(UUID ownerUuid) {
        if (ownerUuid == null) {
            return List.of();
        }
        return storage.values().stream()
                .filter(link -> link.getOwnerUuid().equals(ownerUuid))
                .collect(Collectors.toList());
    }

    @Override
    public boolean deleteByCode(String shortCode) {
        if (shortCode == null || shortCode.isBlank()) {
            return false;
        }
        return storage.remove(shortCode) != null;
    }

    @Override
    public List<ShortLink> deleteExpired(Instant now) {
        List<ShortLink> removedLinks = new ArrayList<>();
        for (ShortLink link : storage.values()) {
            if (link.isExpired(now)) {
                if (storage.remove(link.getShortCode(), link)) {
                    removedLinks.add(link);
                }
            }
        }
        return removedLinks;
    }
}
