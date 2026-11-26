package com.sellspark.SellsHRMS.dto.employee;

import java.time.LocalDate;

import lombok.Data;

@Data
public class EmployeeResponse {

    private Long id;
    private Long userId;
    private String employeeCode;
    private String fullName;
    private String firstName;
    private String lastName;
    private String email;
    private String personalEmail;
    private LocalDate dob;
    private LocalDate doj;
    private LocalDate dateOfJoining;
    private LocalDate dateOfExit;
    private String photoUrl;
    private String phone;
    private String alternatePhone;
    private String gender;
    private String status;
    private String role;
    private String employmentType;
    private String department;
    private Long departmentId;
    private String designation;
    private Long designationId;
    private String reportingToName;
    private Long reportingToId;
    private String organisation;

    private String fatherName;
    private String nationality;
    private String maritalStatus;
    private String referenceName;
    private String referencePhone;

    private String aadharNumber;
    private String panNumber;
    private String uanNumber;

    private AddressDTO localAddress;
    private AddressDTO permanentAddress;
}
