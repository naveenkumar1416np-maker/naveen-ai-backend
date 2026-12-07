
package com.example.demo;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class ChatController {

    private final RestClient groqClient;

    public ChatController() {
        this.groqClient = RestClient.builder()
                .baseUrl("https://api.groq.com/openai/v1")
                .build();
    }

    @GetMapping("/status")
    public String status() {
        return "Naveen AI Backend is Working!";
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, String>> chat(
            @RequestBody Map<String, String> request) {

        try {
            String message = request.get("message");

            if (message == null || message.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("reply", "Please enter a message."));
            }

            String apiKey = System.getenv("GROQ_API_KEY");

            if (apiKey == null || apiKey.isBlank()) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("reply", "GROQ_API_KEY is not configured."));
            }

            Map response = groqClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .body(Map.of(
                            "model", "openai/gpt-oss-20b",
                            "messages", List.of(
                                    Map.of("role", "system",
                                            "content", "You are Naveen AI, a helpful assistant."),
                                    Map.of("role", "user", "content", message)
                            )
                    ))
                    .retrieve()
                    .body(Map.class);

            List choices = (List) response.get("choices");
            Map firstChoice = (Map) choices.get(0);
            Map assistantMessage = (Map) firstChoice.get("message");

            String reply = String.valueOf(assistantMessage.get("content"));

            return ResponseEntity.ok(Map.of("reply", reply));

        } catch (RestClientResponseException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("reply", "Groq API error: " + e.getStatusCode()));

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("reply", "Backend error: " + e.getMessage()));
        }
    }
}
