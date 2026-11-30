package ru.my.corp.shortener.service.impl;

import ru.my.corp.shortener.service.api.CodeGenerator;

import java.security.SecureRandom;

/**
 * Реализация генератора случайных кодов на базе алфавита Base62 (a-z, A-Z, 0-9).
 */
public class Base62CodeGenerator implements CodeGenerator {

    /**
     * Алфавит символов для генерации коротких кодов.
     */
    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    /**
     * Криптографически стойкий генератор случайных чисел.
     */
    private final SecureRandom random = new SecureRandom();

    @Override
    public String generate(int length) {
        if (length <= 0) {
            throw new IllegalArgumentException("Длина кода должна быть больше нуля.");
        }
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            int index = random.nextInt(ALPHABET.length());
            sb.append(ALPHABET.charAt(index));
        }
        return sb.toString();
    }
}
