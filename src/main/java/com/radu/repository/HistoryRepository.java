package com.radu.repository;

import java.util.List;

import com.radu.model.History;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoryRepository extends JpaRepository<History, Long> {

    List<History> findByIdMemberOrderByDateStartDesc(Long idMember);

    boolean existsByIdPackage(Long idPackage);

    long deleteByIdMember(Long idMember);
}
