package com.restaurant.model;

/**
 * System-wide visitor and reservation statistics for admin/manager dashboards.
 */
public class Statistics {

    private int totalUsers;
    private int totalRestaurants;
    private int totalReservations;
    private int pendingReservations;
    private int confirmedReservations;
    private int cancelledReservations;
    private int totalReviews;

    public Statistics() {
    }

    public int getTotalUsers() {
        return totalUsers;
    }

    public void setTotalUsers(int totalUsers) {
        this.totalUsers = totalUsers;
    }

    public int getTotalRestaurants() {
        return totalRestaurants;
    }

    public void setTotalRestaurants(int totalRestaurants) {
        this.totalRestaurants = totalRestaurants;
    }

    public int getTotalReservations() {
        return totalReservations;
    }

    public void setTotalReservations(int totalReservations) {
        this.totalReservations = totalReservations;
    }

    public int getPendingReservations() {
        return pendingReservations;
    }

    public void setPendingReservations(int pendingReservations) {
        this.pendingReservations = pendingReservations;
    }

    public int getConfirmedReservations() {
        return confirmedReservations;
    }

    public void setConfirmedReservations(int confirmedReservations) {
        this.confirmedReservations = confirmedReservations;
    }

    public int getCancelledReservations() {
        return cancelledReservations;
    }

    public void setCancelledReservations(int cancelledReservations) {
        this.cancelledReservations = cancelledReservations;
    }

    public int getTotalReviews() {
        return totalReviews;
    }

    public void setTotalReviews(int totalReviews) {
        this.totalReviews = totalReviews;
    }
}
