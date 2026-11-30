package ru.my.corp.shortener;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.my.corp.shortener.service.api.CodeGenerator;
import ru.my.corp.shortener.service.impl.Base62CodeGenerator;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для {@link Base62CodeGenerator}.
 */
class Base62CodeGeneratorTest {

    private final CodeGenerator generator = new Base62CodeGenerator();

    @Test
    @DisplayName("Генерация кода строго заданной длины из символов Base62")
    void shouldGenerateCodeOfRequestedLengthAndAlphabet() {
        String code = generator.generate(6);

        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(code.matches("^[0-9A-Za-z]+$"), "Код должен содержать только символы Base62");
    }

    @Test
    @DisplayName("Отсутствие коллизий при генерации 1000 кодов подряд")
    void shouldGenerateUniqueCodes() {
        Set<String> generated = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            generated.add(generator.generate(6));
        }
        assertEquals(1000, generated.size());
    }

    @Test
    @DisplayName("Исключение при запросе кода неположительной длины")
    void shouldThrowExceptionWhenLengthIsNotPositive() {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(0));
        assertThrows(IllegalArgumentException.class, () -> generator.generate(-5));
    }
}
