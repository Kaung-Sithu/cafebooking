package ie.dbs.cafebooking.common;

import org.springframework.validation.BindingResult;

/**
 * Small helper so every controller turns a BusinessRuleException into a
 * form error in the same way.
 */
public final class FormErrors {

    private FormErrors() {
    }

    public static void apply(BusinessRuleException ex, BindingResult bindingResult) {
        if (ex.hasField()) {
            bindingResult.rejectValue(ex.getField(), "business.rule", ex.getMessage());
        } else {
            bindingResult.reject("business.rule", ex.getMessage());
        }
    }
}
