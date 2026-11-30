package ru.my.corp.shortener.ui;

import lombok.RequiredArgsConstructor;
import ru.my.corp.shortener.config.AppConfig;
import ru.my.corp.shortener.model.ShortLink;
import ru.my.corp.shortener.service.api.LinkShortenerService;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;
import java.util.UUID;

/**
 * Интерактивный консольный интерфейс (CLI) для взаимодействия пользователя с сервисом сокращения ссылок.
 */
@RequiredArgsConstructor
public class ConsoleUI {

    /**
     * Форматтер даты и времени для отображения срока действия ссылок.
     */
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")
        .withZone(ZoneId.systemDefault());

    private final LinkShortenerService shortenerService;
    private final AppConfig appConfig;
    private final Scanner scanner = new Scanner(System.in);

    /**
     * Текущий UUID пользователя в активной консольной сессии.
     */
    private UUID currentUserUuid;

    /**
     * Запуск основного цикла чтения и обработки команд пользователя.
     */
    public void start() {
        System.out.println("=== Сервис сокращения ссылок (URL Shortener) ===");
        System.out.println("Введите '7' для просмотра подробной справки и примеров команд.");

        boolean running = true;
        while (running) {
            printHeader();
            String command = scanner.nextLine().trim();

            try {
                switch (command) {
                    case "1" -> handleCreateLink();
                    case "2" -> handleRedirect();
                    case "3" -> handleShowMyLinks();
                    case "4" -> handleUpdateLimit();
                    case "5" -> handleDeleteLink();
                    case "6" -> handleSwitchUser();
                    case "7", "help" -> printHelp();
                    case "0", "exit" -> running = false;
                    default -> System.out.println("[ОШИБКА] Неизвестная команда. Выберите пункт от 0 до 7.");
                }
            } catch (Exception e) {
                System.out.println("[ОШИБКА] " + e.getMessage());
            }
        }
        System.out.println("Работа сервиса завершена. До свидания!");
    }

    /**
     * Вывод заголовка меню с отображением текущего UUID сессии.
     */
    private void printHeader() {
        String userStatus = (currentUserUuid != null)
            ? currentUserUuid.toString()
            : "не назначен (сгенерируется автоматически при создании первой ссылки)";

        System.out.println("\n------------------------------------------------------------");
        System.out.println("Текущий пользователь (UUID): " + userStatus);
        System.out.println("1. Сократить длинную ссылку");
        System.out.println("2. Перейти по короткой ссылке (редирект в браузер)");
        System.out.println("3. Мои ссылки (просмотр активных ссылок и статистики)");
        System.out.println("4. Изменить лимит переходов по ссылке");
        System.out.println("5. Удалить ссылку");
        System.out.println("6. Сменить / ввести UUID пользователя");
        System.out.println("7. Справка (Help)");
        System.out.println("0. Выход");
        System.out.print("Выберите команду: ");
    }

    /**
     * Обработка команды создания новой короткой ссылки.
     */
    private void handleCreateLink() {
        System.out.print("Введите длинный URL (например, https://baeldung.com): ");
        String url = scanner.nextLine().trim();

        System.out.print("Введите лимит переходов (Enter для значения по умолчанию — "
            + appConfig.getDefaultMaxClicks() + "): ");
        String limitInput = scanner.nextLine().trim();

        Integer maxClicks = null;
        if (!limitInput.isEmpty()) {
            try {
                maxClicks = Integer.parseInt(limitInput);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Лимит переходов должен быть целым положительным числом.");
            }
        }

        boolean isFirstLink = (currentUserUuid == null);
        ShortLink created = shortenerService.createShortLink(url, currentUserUuid, maxClicks);

        if (isFirstLink) {
            this.currentUserUuid = created.getOwnerUuid();
            System.out.println("\n[INFO] Сгенерирован ваш персональный UUID: " + currentUserUuid);
            System.out.println("Сохраните его, чтобы управлять своими ссылками в будущем.");
        }

        String fullShortUrl = shortenerService.buildFullShortUrl(created.getShortCode());
        System.out.println("\n[УСПЕХ] Короткая ссылка создана!");
        System.out.println("Короткая ссылка : " + fullShortUrl);
        System.out.println("Исходный URL    : " + created.getOriginalUrl());
        System.out.println("Лимит переходов : " + created.getMaxClicks());
        System.out.println("Действует до    : " + TIME_FORMATTER.format(created.getExpiresAt()));
    }

    /**
     * Обработка команды перехода по короткой ссылке.
     */
    private void handleRedirect() {
        System.out.print("Введите короткую ссылку (например, " + appConfig.getBaseUrl() + "3DZHeG) или её код: ");
        String input = scanner.nextLine().trim();

        String resultMessage = shortenerService.redirect(input);
        System.out.println("\n[УСПЕХ] " + resultMessage);
    }

    /**
     * Вывод всех активных ссылок текущего пользователя.
     */
    private void handleShowMyLinks() {
        if (currentUserUuid == null) {
            System.out.println("[INFO] У вас еще нет созданных ссылок (UUID не назначен).");
            return;
        }

        List<ShortLink> links = shortenerService.getUserLinks(currentUserUuid);
        if (links.isEmpty()) {
            System.out.println("[INFO] У вас нет активных ссылок.");
            return;
        }

        System.out.println("\n--- Ваши активные ссылки (" + links.size() + ") ---");
        for (ShortLink link : links) {
            System.out.printf("• %s -> %s | Переходы: %d/%d | Действует до: %s%n",
                shortenerService.buildFullShortUrl(link.getShortCode()),
                link.getOriginalUrl(),
                link.getCurrentClicks(),
                link.getMaxClicks(),
                TIME_FORMATTER.format(link.getExpiresAt()));
        }
    }

    /**
     * Обработка команды редактирования лимита переходов владельцем ссылки.
     */
    private void handleUpdateLimit() {
        ensureUserAuthenticated();
        System.out.print("Введите короткую ссылку или её код: ");
        String code = scanner.nextLine().trim();

        System.out.print("Введите новый максимальный лимит переходов: ");
        String limitStr = scanner.nextLine().trim();
        int newLimit;
        try {
            newLimit = Integer.parseInt(limitStr);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Новый лимит должен быть целым числом.");
        }

        shortenerService.updateClickLimit(code, currentUserUuid, newLimit);
        System.out.println("[УСПЕХ] Лимит переходов для ссылки обновлен до " + newLimit + ".");
    }

    /**
     * Обработка команды удаления ссылки её владельцем.
     */
    private void handleDeleteLink() {
        ensureUserAuthenticated();
        System.out.print("Введите короткую ссылку или её код для удаления: ");
        String code = scanner.nextLine().trim();

        shortenerService.deleteLink(code, currentUserUuid);
        System.out.println("[УСПЕХ] Ссылка успешно удалена.");
    }

    /**
     * Смена активного UUID пользователя или выход из текущей сессии для генерации нового UUID.
     */
    private void handleSwitchUser() {
        System.out.println("1. Ввести существующий UUID пользователя");
        System.out.println("2. Сбросить текущий UUID (начать как новый пользователь)");
        System.out.print("Выберите действие: ");
        String choice = scanner.nextLine().trim();

        if ("1".equals(choice)) {
            System.out.print("Вставьте UUID: ");
            String rawUuid = scanner.nextLine().trim();
            try {
                this.currentUserUuid = UUID.fromString(rawUuid);
                System.out.println("[УСПЕХ] Активный пользователь изменен на: " + currentUserUuid);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Некорректный формат UUID.");
            }
        } else if ("2".equals(choice)) {
            this.currentUserUuid = null;
            System.out.println("[УСПЕХ] Сессия сброшена. Новый UUID будет создан при следующем сокращении ссылки.");
        } else {
            System.out.println("[ОШИБКА] Неизвестный выбор.");
        }
    }

    /**
     * Проверка наличия активного UUID перед операциями администрирования.
     */
    private void ensureUserAuthenticated() {
        if (currentUserUuid == null) {
            throw new SecurityException("Операция недоступна: сначала создайте ссылку или введите свой UUID (команда 6).");
        }
    }

    /**
     * Вывод подробной справки по работе с сервисом.
     */
    private void printHelp() {
        System.out.println("\n=== Справка по использованию сервиса ===");
        System.out.println("• Сокращение ссылки (1): вставьте полный URL (с http:// или https://) и задайте лимит кликов.");
        System.out.println("  Разные пользователи (с разными UUID) получают уникальные коды даже на одинаковый URL.");
        System.out.println("• Переход (2): введите короткую ссылку (например, clck.ru/3DZHeG) или только код (3DZHeG).");
        System.out.println("  При достижении лимита кликов или истечении TTL (" + appConfig.getDefaultTtlSeconds()
            + " сек.) ссылка блокируется и удаляется.");
        System.out.println("• Права доступа (4, 5): менять лимит и удалять ссылку может только её создатель (по UUID).");
        System.out.println("• Мультипользовательский режим (6): используйте команду 6, чтобы переключиться на другого пользователя.");
    }
}
