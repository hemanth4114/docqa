package com.panscience.docqa.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class AssemblyAIService {

    @Value("${assemblyai.api.key}")
    private String apiKey;

    private final WebClient webClient;

    public AssemblyAIService(WebClient.Builder builder) {
        this.webClient = builder
            .baseUrl("https://api.assemblyai.com/v2")
            .build();
    }

    public String transcribeFile(String filePath) throws IOException, InterruptedException {
        byte[] fileBytes = Files.readAllBytes(Paths.get(filePath));

        String uploadUrl = webClient.post()
                .uri("/upload")
                .header("authorization", apiKey)
                .header("Content-Type", "application/octet-stream")
                .bodyValue(fileBytes)
                .retrieve()
                .bodyToMono(String.class)
                .block();

        String audioUrl = new JSONObject(uploadUrl).getString("upload_url");

        JSONObject transcriptRequest = new JSONObject();
        transcriptRequest.put("audio_url", audioUrl);

        String transcriptResponse = webClient.post()
                .uri("/transcript")
                .header("authorization", apiKey)
                .header("Content-Type", "application/json")
                .bodyValue(transcriptRequest.toString())
                .retrieve()
                .bodyToMono(String.class)
                .block();

        String transcriptId = new JSONObject(transcriptResponse).getString("id");

        while (true) {
            Thread.sleep(3000);
            String pollResponse = webClient.get()
                    .uri("/transcript/" + transcriptId)
                    .header("authorization", apiKey)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            JSONObject pollJson = new JSONObject(pollResponse);
            String status = pollJson.getString("status");

            if ("completed".equals(status)) {
                return pollJson.getString("text");
            } else if ("error".equals(status)) {
                return "Transcription failed";
            }
        }
    }
}