package edu.estu.bim2005.annotation;

import edu.estu.bim2005.exceptions.ValidationException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public final class AnnotationValidator {
    private AnnotationValidator() {}

    public static void validate(Object target) {
        if (target == null) {
            throw new ValidationException("Validated object cannot be null.");
        }
        List<String> errors = new ArrayList<>();
        for (Field field : target.getClass().getDeclaredFields()) {
            field.setAccessible(true);
            try {
                Object value = field.get(target);
                NotBlank notBlank = field.getAnnotation(NotBlank.class);
                if (notBlank != null && (value == null || value.toString().isBlank())) {
                    errors.add(field.getName() + ": " + notBlank.message());
                }
                Range range = field.getAnnotation(Range.class);
                if (range != null && value instanceof Number num) {
                    long v = num.longValue();
                    if (v < range.min() || v > range.max()) {
                        errors.add(field.getName() + ": " + v + " must be between " + range.min() + " and " + range.max());
                    }
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot inspect field " + field.getName(), e);
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(String.join("; ", errors));
        }
    }
}