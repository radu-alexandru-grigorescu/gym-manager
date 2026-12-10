package com.radu.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceAlreadyExistsException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.History;
import com.radu.model.Member;
import com.radu.repository.HistoryRepository;
import com.radu.repository.MemberRepository;
import com.radu.repository.SubscriptionRepository;

/**
 * A member's current subscription (idSubscription, dateStart, dateEnd) is changed only by {@link #renew}.
 * Whether it is active or expired follows from dateEnd; nothing clears it when it runs out.
 */
@Service
public class MemberService {

    private final MemberRepository memberRepository;
    private final HistoryRepository historyRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final HistoryService historyService;

    public MemberService(MemberRepository memberRepository, HistoryRepository historyRepository,
                         SubscriptionRepository subscriptionRepository, HistoryService historyService) {
        this.memberRepository = memberRepository;
        this.historyRepository = historyRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.historyService = historyService;
    }

    public Member findById(Long id) throws ResourceNotFoundException {
        return memberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cannot find member with id: " + id));
    }

    public List<Member> findAll(int pageNumber, int rowPerPage) {
        return memberRepository.findAll(PageRequest.of(pageNumber - 1, rowPerPage, Sort.by("id").ascending()))
                .getContent();
    }

    public List<Member> findAll() {
        return memberRepository.findAll();
    }

    public long count() {
        return memberRepository.count();
    }

    @Transactional
    public Member create(Member member) throws BadResourceException, ResourceAlreadyExistsException {
        member.setId(null);
        if (memberRepository.existsByEmailIgnoreCase(member.getEmail())) {
            throw new ResourceAlreadyExistsException("A member with email " + member.getEmail() + " already exists");
        }
        if (member.getIdSubscription() != null && !subscriptionRepository.existsById(member.getIdSubscription())) {
            throw new BadResourceException("idSubscription: no subscription with id " + member.getIdSubscription());
        }
        return memberRepository.save(member);
    }

    /** Updates the member's personal details. The current subscription is kept as it is; see {@link #renew}. */
    @Transactional
    public Member update(Long id, Member changes) throws ResourceNotFoundException, ResourceAlreadyExistsException {
        Member member = findById(id);
        if (memberRepository.existsByEmailIgnoreCaseAndIdNot(changes.getEmail(), id)) {
            throw new ResourceAlreadyExistsException("A member with email " + changes.getEmail() + " already exists");
        }
        member.setFamilyName(changes.getFamilyName());
        member.setPersonalName(changes.getPersonalName());
        member.setEmail(changes.getEmail());
        member.setPhone(changes.getPhone());
        member.setDateRegister(changes.getDateRegister());
        member.setObservations(changes.getObservations());
        return memberRepository.save(member);
    }

    /** Deletes the member and their history. */
    @Transactional
    public void deleteById(Long id) throws ResourceNotFoundException {
        if (!memberRepository.existsById(id)) {
            throw new ResourceNotFoundException("Cannot find member with id: " + id);
        }
        historyRepository.deleteByIdMember(id);
        memberRepository.deleteById(id);
    }

    /**
     * Renews a member's subscription: records a history entry and makes it the member's
     * current subscription (idSubscription, dateStart, dateEnd), in one transaction.
     */
    @Transactional(rollbackFor = Exception.class)
    public History renew(Long id, History entry) throws ResourceNotFoundException, BadResourceException {
        Member member = findById(id);
        entry.setIdMember(id);
        History saved = historyService.create(entry);

        member.setIdSubscription(saved.getIdPackage());
        member.setDateStart(saved.getDateStart());
        member.setDateEnd(saved.getDateEnd());
        memberRepository.save(member);
        return saved;
    }
}
