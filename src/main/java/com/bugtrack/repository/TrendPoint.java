package com.bugtrack.repository;

import java.time.LocalDate;

/**
 * Bugs opened and closed on one day, used for the open-versus-closed trend (FR-13).
 *
 * @param date   the day
 * @param opened how many bugs were created that day
 * @param closed how many bugs were closed that day
 */
public record TrendPoint(LocalDate date, long opened, long closed) {
}