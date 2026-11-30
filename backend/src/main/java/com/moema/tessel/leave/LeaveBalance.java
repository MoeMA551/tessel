package com.moema.tessel.leave;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A person's vacation allowance for one year. */
@Entity
@Table(name = "leave_balances")
public class LeaveBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "leave_year", nullable = false)
    private int leaveYear;

    @Column(name = "days_total", nullable = false)
    private int daysTotal;

    protected LeaveBalance() {
        // for JPA
    }

    public LeaveBalance(Long userId, int leaveYear, int daysTotal) {
        this.userId = userId;
        this.leaveYear = leaveYear;
        this.daysTotal = daysTotal;
    }

    public Long getUserId() {
        return userId;
    }

    public int getLeaveYear() {
        return leaveYear;
    }

    public int getDaysTotal() {
        return daysTotal;
    }
}
