package com.university.sis.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller (or a single handler method) as available only to one role.
 * AuthInterceptor reads it from the handler Spring actually selected, so the check
 * cannot be bypassed by writing the URL differently (e.g. percent-encoding).
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresRole {
    AuthSession.Role value();
}
