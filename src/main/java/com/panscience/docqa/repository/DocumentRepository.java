package com.panscience.docqa.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.panscience.docqa.model.Document;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {
}