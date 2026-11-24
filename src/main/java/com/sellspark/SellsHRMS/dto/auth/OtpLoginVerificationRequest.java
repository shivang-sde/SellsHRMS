package com.sellspark.SellsHRMS.dto.auth;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OtpLoginVerificationRequest {
    private String otpCode;
}
