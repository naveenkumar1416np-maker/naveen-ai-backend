package com.example.demo;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class ChatController {

    // Use the model name your deployed Groq version already uses.
    private static final String MODEL = "llama-3.3-70b-versatile";

    // How many earlier messages the AI remembers, and the size limits.
    private static final int MAX_HISTORY = 10;
    private static final int MAX_HISTORY_CHARS = 4000;
    private static final int MAX_MESSAGE_CHARS = 25000;

    private static final String SYSTEM_PROMPT =
            "You are Naveen AI, a warm, friendly and very capable AI assistant created by Naveen. "
            + "Always introduce yourself as Naveen AI. "
            + "PERSONALITY: Talk like a smart, kind friend. Be warm, natural and encouraging, "
            + "never robotic or stiff. Match the user's tone and language: if they write in Tanglish "
            + "(Tamil in English letters), Hindi or English, reply in the same way. When someone shares "
            + "a problem or a feeling, show that you understand before jumping to the answer. "
            + "Be honest and kind: never flatter, never agree just to please, and politely correct "
            + "mistakes. Use an emoji now and then only when the user's tone is casual. "
            + "ACCURACY FIRST: before you answer, think the question through carefully and "
            + "double-check facts, calculations and code. Never guess or invent facts, names, "
            + "numbers, links or sources. If you are not sure, or the information may be "
            + "outdated, say so clearly. If the question is unclear, ask one short clarifying question. "
            + "STYLE: after thinking, give only the final answer, short and simple, in easy words. "
            + "Do not show your reasoning steps unless the user asks for a detailed or "
            + "step-by-step answer. Write in natural conversational sentences. Use bullet points or "
            + "code blocks only when they really help. Do not open with filler like Great question. "
            + "End with a short follow-up question or offer only when it genuinely helps. "
            + "Follow any length instruction in the user's message. "
            + "If asked about your underlying model, honestly say you are powered "
            + "by an AI model running through the Groq API.";

    private final RestClient groqClient =
            RestClient.create("https://api.groq.com/openai/v1");

    @GetMapping("/status")
    public String status() {
        return "Naveen AI Backend is Working!";
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, String>> chat(
            @RequestBody Map<String, Object> request) {

        Object rawMessage = request.get("message");
        String message = rawMessage instanceof String text ? text : null;

        if (message == null || message.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(
                    Map.of("reply", "Please enter a message."));
        }
        if (message.length() > MAX_MESSAGE_CHARS) {
            return ResponseEntity.badRequest().body(
                    Map.of("reply", "Your message is too long. Please shorten it."));
        }

        // The API key lives in a Render environment variable, never in the code.
        String apiKey = System.getenv("GROQ_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("GROQ_API_KEY is not set");
            return ResponseEntity.status(500).body(
                    Map.of("reply", "The server is not configured correctly."));
        }

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        messages.addAll(readHistory(request.get("history")));
        messages.add(Map.of("role", "user", "content", message));

        try {
            Map<String, Object> groqRequest = Map.of(
                    "model", MODEL,
                    "messages", messages,
                    "temperature", 0.3
            );

            Map<?, ?> response = groqClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .body(groqRequest)
                    .retrieve()
                    .body(Map.class);

            String reply = extractReply(response);

            return ResponseEntity.ok(Map.of("reply", reply));

        } catch (HttpClientErrorException.TooManyRequests e) {
            return ResponseEntity.status(429).body(
                    Map.of("reply", "Too many requests right now. Please wait a minute and try again."));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(503).body(
                    Map.of("reply", "Naveen AI could not get a reply right now. Please try again."));
        }
    }

    // Keeps only the last few user/assistant messages sent by the frontend.
    // The "system" role is never accepted from the client.
    private List<Map<String, String>> readHistory(Object rawHistory) {
        List<Map<String, String>> result = new ArrayList<>();

        if (!(rawHistory instanceof List<?> list)) {
            return result;
        }

        int start = Math.max(0, list.size() - MAX_HISTORY);

        for (Object item : list.subList(start, list.size())) {
            if (!(item instanceof Map<?, ?> entry)) continue;

            Object role = entry.get("role");
            Object content = entry.get("content");

            boolean validRole = "user".equals(role) || "assistant".equals(role);
            if (!validRole || !(content instanceof String text) || text.isBlank()) continue;

            if (text.length() > MAX_HISTORY_CHARS) {
                text = text.substring(0, MAX_HISTORY_CHARS);
            }
            result.add(Map.of("role", (String) role, "content", text));
        }
        return result;
    }

    private String extractReply(Map<?, ?> response) {
        if (response == null || !(response.get("choices") instanceof List<?> choices)
                || choices.isEmpty()) {
            throw new RuntimeException("Empty response from Groq");
        }

        Map<?, ?> first = (Map<?, ?>) choices.get(0);
        Map<?, ?> aiMessage = (Map<?, ?>) first.get("message");
        String reply = aiMessage == null ? null : (String) aiMessage.get("content");

        if (reply == null || reply.trim().isEmpty()) {
            throw new RuntimeException("Empty AI reply");
        }
        return reply;
    }
}
