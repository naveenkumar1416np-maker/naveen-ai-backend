
package com.example.demo;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class ChatController {

    private final RestClient groqClient =
            RestClient.create("https://api.groq.com/openai/v1");

    private static final String SYSTEM_PROMPT =
            "You are Naveen AI, a helpful, friendly and intelligent AI assistant. "
            + "Your creator is Naveen. Always introduce yourself as Naveen AI. "
            + "Answer clearly and politely. "
            + "Explain difficult topics in simple language.";

    @GetMapping("/status")
    public String status() {
        return "Naveen AI Backend is Working!";
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, String>> chat(
            @RequestBody Map<String, String> request) {

        String message = request.get("message");

        if (message == null || message.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(
                    Map.of("reply", "Please enter a message.")
            );
        }

        String apiKey = System.getenv("GROQ_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.status(503).body(
                    Map.of("reply", "Groq API key is not configured.")
            );
        }

        try {
            Map<String, Object> groqRequest = Map.of(
                    "model", "openai/gpt-oss-20b",
                    "messages", List.of(
                            Map.of(
                                    "role", "system",
                                    "content", SYSTEM_PROMPT
                            ),
                            Map.of(
                                    "role", "user",
                                    "content", message
                            )
                    ),
                    "stream", false
            );

            Map<?, ?> response = groqClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .body(groqRequest)
                    .retrieve()
                    .body(Map.class);

            List<?> choices = (List<?>) response.get("choices");

            Map<?, ?> choice = (Map<?, ?>) choices.get(0);
            Map<?, ?> aiMessage = (Map<?, ?>) choice.get("message");

            String reply = (String) aiMessage.get("content");

            if (reply == null || reply.isBlank()) {
                throw new RuntimeException("Empty AI response");
            }

            return ResponseEntity.ok(Map.of("reply", reply));

        } catch (Exception e) {
            e.printStackTrace();

            return ResponseEntity.status(503).body(
                    Map.of("reply",
                            "Naveen AI is temporarily unavailable. Please try again.")
            );
        }
    }
}
