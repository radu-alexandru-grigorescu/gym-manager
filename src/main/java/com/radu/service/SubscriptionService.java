package com.radu.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.radu.exception.ResourceInUseException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.Subscription;
import com.radu.repository.HistoryRepository;
import com.radu.repository.MemberRepository;
import com.radu.repository.SubscriptionRepository;

@Service
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final MemberRepository memberRepository;
    private final HistoryRepository historyRepository;

    public SubscriptionService(SubscriptionRepository subscriptionRepository, MemberRepository memberRepository,
                               HistoryRepository historyRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.memberRepository = memberRepository;
        this.historyRepository = historyRepository;
    }

    public Subscription findById(Long id) throws ResourceNotFoundException {
        return subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cannot find subscription with id: " + id));
    }

    public List<Subscription> findAll(int pageNumber, int rowPerPage) {
        return subscriptionRepository.findAll(PageRequest.of(pageNumber - 1, rowPerPage, Sort.by("id").ascending()))
                .getContent();
    }

    public List<Subscription> findAll() {
        return subscriptionRepository.findAll();
    }

    public long count() {
        return subscriptionRepository.count();
    }

    @Transactional
    public Subscription create(Subscription subscription) {
        subscription.setId(null);
        return subscriptionRepository.save(subscription);
    }

    @Transactional
    public Subscription update(Long id, Subscription subscription) throws ResourceNotFoundException {
        if (!subscriptionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Cannot find subscription with id: " + id);
        }
        subscription.setId(id);
        return subscriptionRepository.save(subscription);
    }

    /** Refuses to delete a subscription that a member holds or that appears in history. */
    @Transactional
    public void deleteById(Long id) throws ResourceNotFoundException, ResourceInUseException {
        if (!subscriptionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Cannot find subscription with id: " + id);
        }
        if (memberRepository.existsByIdSubscription(id) || historyRepository.existsByIdPackage(id)) {
            throw new ResourceInUseException(
                    "This subscription is used by members or their history and cannot be deleted. Rename it instead.");
        }
        subscriptionRepository.deleteById(id);
    }
}
