package vn.tuyendung.backend.auth.dto;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidLuongValidator implements ConstraintValidator<ValidLuong, Object> {

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        try {
            var luongMinMethod = value.getClass().getMethod("luongMin");
            var luongMaxMethod = value.getClass().getMethod("luongMax");
            Object luongMin = luongMinMethod.invoke(value);
            Object luongMax = luongMaxMethod.invoke(value);
            if (luongMin == null || luongMax == null) {
                return true;
            }
            long min = luongMin instanceof Number n ? n.longValue() : 0L;
            long max = luongMax instanceof Number m ? m.longValue() : 0L;
            return min <= max;
        } catch (Exception e) {
            return false;
        }
    }
}
