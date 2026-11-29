package com.ecommerce.store.service;

/** An admin made a manager account; stored with it. The password is never in the event. */
public record StaffCreated(long userId) {
}
