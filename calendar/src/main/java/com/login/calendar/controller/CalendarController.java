package com.login.calendar.controller;

import com.login.calendar.dto.CalendarEventDto;
import com.login.calendar.service.CalendarService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.logging.Logger;

@RestController
@RequestMapping("/api/calendar")
@CrossOrigin(originPatterns = "*", allowCredentials = "true")
public class CalendarController {

    private static final Logger logger = Logger.getLogger(CalendarController.class.getName());

    @Autowired
    private CalendarService service;

    @GetMapping("/events")
    public ResponseEntity<Object> getCalendarEvents(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new Object() {
                public final boolean success = false;
                public final String message = "Autorización requerida. Encabezado 'Authorization' no encontrado o inválido.";
            });
        }

        try {
            String googleAccessToken = authHeader.substring(7); // Remueve "Bearer "

            // Llama al servicio para obtener los eventos usando el accessToken de Google
            List<CalendarEventDto> events = service.listCalendarEvents(googleAccessToken);

            Object response = new Object() {
                public final boolean success = true;
                public final String message = "Eventos del calendario obtenidos exitosamente";
                public final int eventCount = events.size();
                public final List<CalendarEventDto> eventsList = events;
                public final long timestamp = System.currentTimeMillis();
                public final String note = "Mostrando próximos " + events.size() + " eventos";
            };
            return ResponseEntity.ok().body(response);

        } catch (Exception e) {
            logger.severe("Error al obtener eventos del calendario: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new Object() {
                        public final boolean success = false;
                        public final String message = "Error interno del servidor: " + e.getMessage();
                    });
        }
    }
}
