
package com.example.demo;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class ChatController {

    private final RestClient ollamaClient =
            RestClient.create("http://localhost:11434");

    private static final String SYSTEM_PROMPT =
            "You are Naveen AI, a helpful, friendly and intelligent AI assistant. "
            + "Your creator is Naveen. Always introduce yourself as Naveen AI. "
            + "Answer clearly and politely. "
            + "Explain difficult topics in simple language. "
            + "If asked about your underlying model, honestly say you use "
            + "Qwen 2.5 running locally through Ollama.";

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

        try {

            Map<String, Object> ollamaRequest = Map.of(
                    "model", "qwen2.5:3b",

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

            Map<?, ?> response = ollamaClient.post()
                    .uri("/api/chat")
                    .body(ollamaRequest)
                    .retrieve()
                    .body(Map.class);

            if (response == null || response.get("message") == null) {
                throw new RuntimeException("Empty response from Ollama");
            }

            Map<?, ?> aiMessage =
                    (Map<?, ?>) response.get("message");

            String reply = (String) aiMessage.get("content");

            if (reply == null || reply.trim().isEmpty()) {
                throw new RuntimeException("Empty AI reply");
            }

            return ResponseEntity.ok(
                    Map.of("reply", reply)
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.status(503).body(
                    Map.of(
                            "reply",
                            "Unable to connect to Ollama. Please check whether Ollama is running."
                    )
            );
        }
    }
}
