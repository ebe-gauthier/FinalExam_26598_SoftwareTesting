package com.campus.events.security;

import com.campus.events.model.Role;

import java.lang.annotation.*;

/**
 * Marks an endpoint as requiring authentication. If roles are given the caller must hold one of them (RBAC, REQ-2).
 * Endpoints without this annotation are public.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Auth {
    Role[] value() default {};
}
