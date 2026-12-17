package com.sellspark.SellsHRMS.controller.api.connect;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.sellspark.SellsHRMS.service.connect.ConnectRemoteService;

/** Maps {@link ConnectRemoteService.RemoteException} to the safe JSON envelope. */
@RestControllerAdvice(assignableTypes = ConnectRemoteController.class)
public class ConnectRemoteErrorAdvice {

    @ExceptionHandler(ConnectRemoteService.RemoteException.class)
    public ResponseEntity<Map<String, Object>> handle(ConnectRemoteService.RemoteException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(Map.of("error", ex.getCode(), "code", ex.getCode()));
    }
}
