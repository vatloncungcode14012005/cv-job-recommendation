package vn.tuyendung.backend.common.dto;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidLuongValidator implements ConstraintValidator<ValidLuong, Object> {

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        try {
            var minMethod = value.getClass().getMethod("desiredSalaryMin");
            var maxMethod = value.getClass().getMethod("desiredSalaryMax");
            Object minVal = minMethod.invoke(value);
            Object maxVal = maxMethod.invoke(value);
            if (minVal == null || maxVal == null) {
                return true;
            }
            long min = minVal instanceof Number n ? n.longValue() : 0L;
            long max = maxVal instanceof Number m ? m.longValue() : 0L;
            return min <= max;
        } catch (Exception e) {
            return false;
        }
    }
}
