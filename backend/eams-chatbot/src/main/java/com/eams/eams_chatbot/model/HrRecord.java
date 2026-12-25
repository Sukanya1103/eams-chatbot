package com.eams.eams_chatbot.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@Document(collection = "hr_records")
public class HrRecord {
    @Id private String id;
    private String kind;
    private Map<String, Object> data;
    private Instant createdAt;
    private Instant updatedAt;
}
