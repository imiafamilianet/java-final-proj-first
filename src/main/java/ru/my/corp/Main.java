package ru.my.corp;

import ru.my.corp.shortener.config.AppConfig;
import ru.my.corp.shortener.repository.InMemoryLinkRepository;
import ru.my.corp.shortener.repository.LinkRepository;
import ru.my.corp.shortener.service.api.BrowserLauncher;
import ru.my.corp.shortener.service.api.CodeGenerator;
import ru.my.corp.shortener.service.api.LinkShortenerService;
import ru.my.corp.shortener.service.impl.Base62CodeGenerator;
import ru.my.corp.shortener.service.impl.DesktopBrowserLauncher;
import ru.my.corp.shortener.service.impl.LinkShortenerServiceImpl;
import ru.my.corp.shortener.ui.ConsoleUI;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Главный класс приложения (точка входа).
 * Отвечает за загрузку конфигурации, сборку зависимостей и запуск фонового планировщика очистки.
 */
public class Main {

    /**
     * Точка входа.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        // 1. Загрузка конфигурации из application.yml
        AppConfig appConfig = AppConfig.loadFromResource("application.yaml");

        // 2. Инициализация компонентов через абстракции (интерфейсы)
        LinkRepository linkRepository = new InMemoryLinkRepository();
        CodeGenerator codeGenerator = new Base62CodeGenerator();
        BrowserLauncher browserLauncher = new DesktopBrowserLauncher();
        Clock clock = Clock.systemDefaultZone();

        LinkShortenerService shortenerService = new LinkShortenerServiceImpl(
            linkRepository,
            codeGenerator,
            browserLauncher,
            appConfig,
            clock
        );

        // 3. Запуск фонового планировщика для автоматического удаления ссылок с истекшим TTL
        ScheduledExecutorService cleanupScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ttl-cleanup-worker");
            thread.setDaemon(true);
            return thread;
        });

        cleanupScheduler.scheduleAtFixedRate(() -> {
            List<String> notifications = shortenerService.purgeExpiredLinks();
            notifications.forEach(msg -> System.out.println("\n" + msg));
        }, appConfig.getCleanupIntervalSeconds(), appConfig.getCleanupIntervalSeconds(), TimeUnit.SECONDS);

        // 4. Запуск консольного интерфейса
        try {
            ConsoleUI consoleUI = new ConsoleUI(shortenerService, appConfig);
            consoleUI.start();
        } finally {
            cleanupScheduler.shutdownNow();
        }
    }
}
