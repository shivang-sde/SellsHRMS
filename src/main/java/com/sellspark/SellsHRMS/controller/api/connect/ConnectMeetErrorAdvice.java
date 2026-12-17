package com.sellspark.SellsHRMS.controller.api.connect;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.sellspark.SellsHRMS.service.connect.ConnectMeetService;

/** Maps {@link ConnectMeetService.MeetException} to the safe JSON envelope. */
@RestControllerAdvice(assignableTypes = ConnectMeetController.class)
public class ConnectMeetErrorAdvice {

    @ExceptionHandler(ConnectMeetService.MeetException.class)
    public ResponseEntity<Map<String, Object>> handle(ConnectMeetService.MeetException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(Map.of("error", ex.getCode(), "code", ex.getCode()));
    }
}
