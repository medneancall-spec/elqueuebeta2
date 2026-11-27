package com.med.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.med.model.QueueDayStat;

public interface QueueDayStatRepository extends MongoRepository<QueueDayStat, String> {
}
