package ru.my.corp.shortener.service.impl;

import ru.my.corp.shortener.service.api.BrowserLauncher;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

/**
 * Реализация открытия ссылок в системном браузере через {@link Desktop}.
 */
public class DesktopBrowserLauncher implements BrowserLauncher {

    @Override
    public void open(URI uri) {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            try {
                Desktop.getDesktop().browse(uri);
            } catch (IOException e) {
                throw new RuntimeException("Не удалось открыть браузер для перехода по адресу: " + uri, e);
            }
        } else {
            System.out.println("[INFO] Графический интерфейс недоступен. Перейдите по ссылке вручную: " + uri);
        }
    }
}
