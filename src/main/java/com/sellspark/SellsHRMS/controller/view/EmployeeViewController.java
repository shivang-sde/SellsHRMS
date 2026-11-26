package com.sellspark.SellsHRMS.controller.view;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.holiday.HolidayResponse;
import com.sellspark.SellsHRMS.service.HolidayService;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/employee")
@RequiredArgsConstructor
public class EmployeeViewController {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final HolidayService holidayService;

    @GetMapping("/dashboard")
    public String employeeDashboard(Model model) {

        model.addAttribute("pageTitle", "Employee Dashboard");
        model.addAttribute("contentPage", "employee/dashboard");
        model.addAttribute("pageStyle", "emp-dashboard");
        return "layout/main-layout";
    }

    @GetMapping("/profile")
    public String employeeProfile(Model model) {

        model.addAttribute("pageTitle", "Employee Profile");
        model.addAttribute("contentPage", "employee/employee-detail");
        model.addAttribute("pageScript", "employee/employee-detail");
        model.addAttribute("pageStyle", "employee/employee-detail");
        return "layout/main-layout";
    }

    @GetMapping("/holidays")
    public String employeeHolidays(@RequestParam(required = false) String year,
            @AuthenticationPrincipal UserPrincipal principal, Model model) {

        if (principal == null || principal.getOrganisationId() == null) {
            throw new AccessDeniedException("An employee profile is required");
        }

        LocalDate today = LocalDate.now();
        int selectedYear = parseYear(year, today.getYear());
        List<HolidayResponse> all = holidayService.getAllHolidaysByOrg(principal.getOrganisationId());

        List<Integer> years = all.stream()
                .filter(holiday -> holiday.getHolidayDate() != null)
                .map(holiday -> holiday.getHolidayDate().getYear())
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));
        if (!years.contains(today.getYear())) {
            years.add(today.getYear());
        }
        years.sort(Comparator.reverseOrder());

        List<Map<String, Object>> holidays = all.stream()
                .filter(holiday -> holiday.getHolidayDate() != null
                        && holiday.getHolidayDate().getYear() == selectedYear)
                .sorted(Comparator.comparing(HolidayResponse::getHolidayDate))
                .map(holiday -> holidayView(holiday, today))
                .toList();

        model.addAttribute("pageTitle", "Holidays");
        model.addAttribute("contentPage", "employee/holidays");
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("years", years);
        model.addAttribute("holidays", holidays);
        model.addAttribute("upcomingCount",
                holidays.stream().filter(holiday -> Boolean.FALSE.equals(holiday.get("past"))).count());
        return "layout/main-layout";
    }

    @GetMapping("/salaries")
    public String employeeSalarySlip(Model model) {

        model.addAttribute("pageTitle", "Salary Slips");
        model.addAttribute("contentPage", "employee/salary-slips");
        model.addAttribute("pageScript", "employee/salary-slips");
        model.addAttribute("pageStyle", "employee/salary-slips");
        return "layout/main-layout";
    }

    private int parseYear(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed >= 1900 && parsed <= 2100 ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private Map<String, Object> holidayView(HolidayResponse holiday, LocalDate today) {
        LocalDate date = holiday.getHolidayDate();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("dateText", date.format(DATE_FORMAT));
        row.put("weekday", date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
        row.put("name", holiday.getHolidayName());
        row.put("type", holiday.getHolidayType());
        row.put("mandatory", Boolean.TRUE.equals(holiday.getIsMandatory()));
        row.put("description", holiday.getDescription());
        row.put("past", date.isBefore(today));
        return row;
    }
}
