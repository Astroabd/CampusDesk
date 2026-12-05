package org.abduljaleel.knowledge.repository;

import org.abduljaleel.knowledge.model.Guide;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface GuideRepository extends MongoRepository<Guide, String> {
}
