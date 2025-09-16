package com.login.calendar.service;

import com.login.calendar.dto.CalendarEventDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.util.logging.Logger;
import java.util.ArrayList;
import java.util.List;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;

@Service
public class CalendarService {

    private static final Logger logger = Logger.getLogger(CalendarService.class.getName());

    public List<CalendarEventDto> listCalendarEvents(String googleAccessToken) {
        List<CalendarEventDto> eventList = new ArrayList<>();
        try {
            logger.info("Starting calendar events search...");

            // Construir las credenciales para la API de Google con el accessToken recibido
            AccessToken accessToken = new AccessToken(googleAccessToken, null);
            GoogleCredentials credentials = GoogleCredentials.create(accessToken);

            // Construir el servicio de Google Calendar
            com.google.api.services.calendar.Calendar service =
                    new com.google.api.services.calendar.Calendar.Builder(
                            new NetHttpTransport(),
                            GsonFactory.getDefaultInstance(),
                            new HttpCredentialsAdapter(credentials))
                            .setApplicationName("Google Auth API")
                            .build();

            // Obtener los eventos
            com.google.api.services.calendar.model.Events events = service.events()
                    .list("primary")
                    .setMaxResults(10)
                    .setTimeMin(new com.google.api.client.util.DateTime(System.currentTimeMillis()))
                    .setOrderBy("startTime")
                    .setSingleEvents(true)
                    .execute();

            if (events.getItems() != null && !events.getItems().isEmpty()) {
                for (com.google.api.services.calendar.model.Event event : events.getItems()) {
                    String title = event.getSummary() != null ? event.getSummary() : "No title";
                    String description = event.getDescription() != null ? event.getDescription() : "";
                    String dateTime = "";

                    if (event.getStart() != null) {
                        if (event.getStart().getDateTime() != null) {
                            dateTime = event.getStart().getDateTime().toString();
                        } else if (event.getStart().getDate() != null) {
                            dateTime = event.getStart().getDate().toString();
                        }
                    }

                    eventList.add(new CalendarEventDto(title, description, dateTime));
                }
                logger.info("Found " + eventList.size() + " calendar events");
            } else {
                logger.info("No upcoming events found");
            }

        } catch (Exception e) {
            logger.severe("Error listing calendar events: " + e.getMessage());
            e.printStackTrace();
        }
        return eventList;
    }

    public List<String> createCalendarEvent(String googleAccessToken, String summary, String description, String startDateTime, String endDateTime) {
        List<String> result = new ArrayList<>();
        try {
            logger.info("Creando evento en Google Calendar");

            // Build credentials with the access token
            AccessToken accessToken = new AccessToken(googleAccessToken, null);
            GoogleCredentials credentials = GoogleCredentials.create(accessToken);

            // Build Calendar service
            com.google.api.services.calendar.Calendar service =
                    new com.google.api.services.calendar.Calendar.Builder(
                            new NetHttpTransport(),
                            GsonFactory.getDefaultInstance(),
                            new HttpCredentialsAdapter(credentials))
                            .setApplicationName("Google Auth API")
                            .build();

            // Create event
            com.google.api.services.calendar.model.Event event = new com.google.api.services.calendar.model.Event()
                    .setSummary(summary)
                    .setDescription(description);

            com.google.api.client.util.DateTime startDate = new com.google.api.client.util.DateTime(startDateTime);
            com.google.api.services.calendar.model.EventDateTime start = new com.google.api.services.calendar.model.EventDateTime()
                    .setDateTime(startDate)
                    .setTimeZone("America/Argentina/Buenos_Aires");
            event.setStart(start);

            com.google.api.client.util.DateTime endDate = new com.google.api.client.util.DateTime(endDateTime);
            com.google.api.services.calendar.model.EventDateTime end = new com.google.api.services.calendar.model.EventDateTime()
                    .setDateTime(endDate)
                    .setTimeZone("America/Argentina/Buenos_Aires");
            event.setEnd(end);

            String calendarId = "primary";
            event = service.events().insert(calendarId, event).execute();

            result.add("Evento creado exitosamente: " + event.getHtmlLink());
            logger.info("Evento creado con ID: " + event.getId());

        } catch (Exception e) {
            logger.severe("Error al crear evento en Google Calendar: " + e.getMessage());
            e.printStackTrace();
            result.add("Error al crear evento: " + e.getMessage());
        }
        return result;
    }
}
