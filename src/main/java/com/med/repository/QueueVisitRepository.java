package com.med.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.med.model.QueueVisit;

public interface QueueVisitRepository extends MongoRepository<QueueVisit, String> {
    List<QueueVisit> findByDate(LocalDate date);
}
