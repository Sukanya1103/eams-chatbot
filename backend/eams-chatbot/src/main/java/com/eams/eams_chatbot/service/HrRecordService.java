package com.eams.eams_chatbot.service;

import com.eams.eams_chatbot.model.HrRecord;
import com.eams.eams_chatbot.repository.HrRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service @RequiredArgsConstructor
public class HrRecordService {
    private static final Set<String> KINDS = Set.of(
            "announcements", "policies", "holidays", "leave-config", "leave-balances", "leave-history",
            "wfh-config", "wfh-history", "compoff-config", "compoff-balances", "overtime-requests",
            "overtime-config", "overtime-reports", "activities", "activity-reports", "timesheets",
            "performance", "performance-reports", "documents", "document-templates", "jobs", "applicants",
            "recruitment-reports");
    private final HrRecordRepository repository;

    public List<HrRecord> list(String kind) { return repository.findByKindOrderByUpdatedAtDesc(validateKind(kind)); }
    public HrRecord create(String kind, Map<String, Object> data) {
        validateData(kind, data);
        Instant now = Instant.now();
        return repository.save(HrRecord.builder().kind(kind).data(data).createdAt(now).updatedAt(now).build());
    }
    public HrRecord update(String kind, String id, Map<String, Object> data) {
        validateData(kind, data);
        HrRecord record = repository.findById(id).filter(item -> item.getKind().equals(kind))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found"));
        record.setData(data); record.setUpdatedAt(Instant.now());
        return repository.save(record);
    }
    public void delete(String kind, String id) {
        repository.findById(id).filter(item -> item.getKind().equals(kind))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found"));
        repository.deleteById(id);
    }
    private String validateKind(String kind) {
        if (!KINDS.contains(kind)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown HR record type");
        return kind;
    }
    private void validateData(String kind, Map<String, Object> data) {
        validateKind(kind);
        if (data == null || !(data.get("title") instanceof String title) || title.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A title is required");
        if (kind.equals("holidays") && (!(data.get("date") instanceof String date) || date.isBlank()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A holiday date is required");
    }
}
