package ru.my.corp.shortener.service.api;

/**
 * Контракт генератора уникальных коротких кодов для ссылок.
 */
public interface CodeGenerator {

    /**
     * Генерация случайного короткого кода заданной длины.
     *
     * @param length длина генерируемого кода
     * @return сгенерированный код (например, "3DZHeG")
     */
    String generate(int length);
}
