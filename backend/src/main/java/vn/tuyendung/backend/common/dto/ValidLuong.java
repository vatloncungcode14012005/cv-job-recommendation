package vn.tuyendung.backend.common.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

@Target(TYPE)
@Retention(RUNTIME)
@Documented
@Constraint(validatedBy = ValidLuongValidator.class)
public @interface ValidLuong {
    String message() default "Mức lương tối thiểu không được lớn hơn mức lương tối đa.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
