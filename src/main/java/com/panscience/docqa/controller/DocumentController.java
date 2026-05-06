package com.panscience.docqa.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.panscience.docqa.model.ChatMessage;
import com.panscience.docqa.model.Document;
import com.panscience.docqa.repository.ChatMessageRepository;
import com.panscience.docqa.repository.DocumentRepository;
import com.panscience.docqa.service.AssemblyAIService;
import com.panscience.docqa.service.FileStorageService;
import com.panscience.docqa.service.GeminiService;

@RestController
@RequestMapping("/api")
public class DocumentController {

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private GeminiService geminiService;

    @Autowired
    private AssemblyAIService assemblyAIService;

    // Upload file
    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            String filePath = fileStorageService.storeFile(file);
            String fileType = fileStorageService.getFileType(file.getOriginalFilename());
            String extractedText = "";

            if ("PDF".equals(fileType)) {
                extractedText = fileStorageService.extractTextFromPDF(filePath);
            } else if ("AUDIO".equals(fileType) || "VIDEO".equals(fileType)) {
                extractedText = assemblyAIService.transcribeFile(filePath);
            }

            Document document = new Document();
            document.setFileName(file.getOriginalFilename());
            document.setFileType(fileType);
            document.setFilePath(filePath);
            document.setExtractedText(extractedText);

            Document saved = documentRepository.save(document);
            return ResponseEntity.ok(saved);

        } catch (Exception e) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }

    // Get all documents
    @GetMapping("/documents")
    public ResponseEntity<List<Document>> getAllDocuments() {
        return ResponseEntity.ok(documentRepository.findAll());
    }

    // Get single document
    @GetMapping("/documents/{id}")
    public ResponseEntity<?> getDocument(@PathVariable Long id) {
        return documentRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Ask question
    @PostMapping("/chat/{documentId}")
    public ResponseEntity<?> chat(
            @PathVariable Long documentId,
            @RequestBody Map<String, String> body) {
        try {
            Document document = documentRepository.findById(documentId)
                    .orElseThrow(() -> new RuntimeException("Document not found"));

            String question = body.get("question");
            String answer = geminiService.askQuestion(
                document.getExtractedText(), question);

            ChatMessage message = new ChatMessage();
            message.setDocumentId(documentId);
            message.setUserMessage(question);
            message.setAiResponse(answer);
            chatMessageRepository.save(message);

            return ResponseEntity.ok(Map.of(
                "question", question,
                "answer", answer
            ));

        } catch (Exception e) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }

    // Get chat history
    @GetMapping("/chat/{documentId}/history")
    public ResponseEntity<List<ChatMessage>> getChatHistory(
            @PathVariable Long documentId) {
        return ResponseEntity.ok(
            chatMessageRepository
                .findByDocumentIdOrderByCreatedAtAsc(documentId));
    }

    // Summarize document
    @PostMapping("/summarize/{documentId}")
    public ResponseEntity<?> summarize(@PathVariable Long documentId) {
        try {
            Document document = documentRepository.findById(documentId)
                    .orElseThrow(() -> new RuntimeException("Document not found"));

            String summary = geminiService.summarize(document.getExtractedText());
            return ResponseEntity.ok(Map.of("summary", summary));

        } catch (Exception e) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }

    // Delete document
    @DeleteMapping("/documents/{id}")
    public ResponseEntity<?> deleteDocument(@PathVariable Long id) {
        documentRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Deleted successfully"));
    }
}