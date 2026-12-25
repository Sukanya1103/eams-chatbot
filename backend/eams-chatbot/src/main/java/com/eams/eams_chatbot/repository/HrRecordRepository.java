package com.eams.eams_chatbot.repository;

import com.eams.eams_chatbot.model.HrRecord;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface HrRecordRepository extends MongoRepository<HrRecord, String> {
    List<HrRecord> findByKindOrderByUpdatedAtDesc(String kind);
}
