package ru.my.corp.shortener.service.api;

import java.net.URI;

/**
 * Контракт компонента для открытия целевого URI в браузере пользователя.
 */
public interface BrowserLauncher {

    /**
     * Открывает указанный URI в браузере по умолчанию.
     *
     * @param uri целевой адрес для перехода
     */
    void open(URI uri);
}
