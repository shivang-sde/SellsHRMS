package com.sellspark.SellsHRMS.exception;

import org.springframework.http.HttpStatus;

import com.sellspark.SellsHRMS.exception.core.HRMSException;

public class AttendancePolicyException extends HRMSException {

    public AttendancePolicyException(String reasonCode, String message) {
        super(message, "ATTENDANCE_" + reasonCode, HttpStatus.CONFLICT);
    }
}
