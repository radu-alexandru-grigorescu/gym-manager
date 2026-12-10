package com.radu.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.History;
import com.radu.repository.HistoryRepository;
import com.radu.repository.MemberRepository;
import com.radu.repository.SubscriptionRepository;

@Service
public class HistoryService {

    private final HistoryRepository historyRepository;
    private final MemberRepository memberRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final Validator validator;

    public HistoryService(HistoryRepository historyRepository, MemberRepository memberRepository,
                          SubscriptionRepository subscriptionRepository, Validator validator) {
        this.historyRepository = historyRepository;
        this.memberRepository = memberRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.validator = validator;
    }

    public History findById(Long id) throws ResourceNotFoundException {
        return historyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cannot find history entry with id: " + id));
    }

    public List<History> findAll(int pageNumber, int rowPerPage) {
        return historyRepository.findAll(PageRequest.of(pageNumber - 1, rowPerPage, Sort.by("id").ascending()))
                .getContent();
    }

    public long count() {
        return historyRepository.count();
    }

    /** The member's history, newest first. */
    public List<History> findByMember(Long idMember) {
        return historyRepository.findByIdMemberOrderByDateStartDesc(idMember);
    }

    /** Saves a new entry. Callers set idMember. */
    @Transactional
    public History create(History history) throws BadResourceException {
        history.setId(null);
        validate(history);
        return historyRepository.save(history);
    }

    @Transactional
    public History update(History history) throws BadResourceException, ResourceNotFoundException {
        if (history.getId() == null || !historyRepository.existsById(history.getId())) {
            throw new ResourceNotFoundException("Cannot find history entry with id: " + history.getId());
        }
        validate(history);
        return historyRepository.save(history);
    }

    @Transactional
    public void deleteById(Long id) throws ResourceNotFoundException {
        if (!historyRepository.existsById(id)) {
            throw new ResourceNotFoundException("Cannot find history entry with id: " + id);
        }
        historyRepository.deleteById(id);
    }

    /** Bean Validation constraints, plus: both dates present and in order, member and subscription exist. */
    private void validate(History history) throws BadResourceException {
        Set<ConstraintViolation<History>> violations = validator.validate(history);
        List<String> errors = violations.stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .sorted()
                .collect(Collectors.toCollection(ArrayList::new));

        if (history.getDateStart() == null) errors.add("dateStart: must not be null");
        if (history.getDateEnd() == null) errors.add("dateEnd: must not be null");
        if (history.getDateStart() != null && history.getDateEnd() != null
                && history.getDateEnd().isBefore(history.getDateStart())) {
            errors.add("dateEnd: must not be before dateStart");
        }
        if (history.getIdMember() != null && !memberRepository.existsById(history.getIdMember())) {
            errors.add("idMember: no member with id " + history.getIdMember());
        }
        if (history.getIdPackage() != null && !subscriptionRepository.existsById(history.getIdPackage())) {
            errors.add("idPackage: no subscription with id " + history.getIdPackage());
        }

        if (!errors.isEmpty()) {
            BadResourceException exc = new BadResourceException("Invalid history entry: " + String.join("; ", errors));
            errors.forEach(exc::addErrorMessage);
            throw exc;
        }
    }
}
