package com.radu.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceAlreadyExistsException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.History;
import com.radu.model.Member;
import com.radu.service.HistoryService;
import com.radu.service.MemberService;

@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService memberService;
    private final HistoryService historyService;

    public MemberController(MemberService memberService, HistoryService historyService) {
        this.memberService = memberService;
        this.historyService = historyService;
    }

    @GetMapping
    public PageResponse<Member> list(@RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int size) {
        return new PageResponse<>(memberService.findAll(page, size), memberService.count(), page, size);
    }

    @GetMapping("/all")
    public List<Member> all() {
        return memberService.findAll();
    }

    @GetMapping("/{id}")
    public Member get(@PathVariable long id) throws ResourceNotFoundException {
        return memberService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Member create(@Valid @RequestBody Member member) throws BadResourceException, ResourceAlreadyExistsException {
        return memberService.create(member);
    }

    /** Updates personal details only; the current subscription changes through POST /{id}/renew. */
    @PutMapping("/{id}")
    public Member update(@PathVariable long id, @Valid @RequestBody Member member)
            throws ResourceNotFoundException, ResourceAlreadyExistsException {
        return memberService.update(id, member);
    }

    /** Deletes the member together with their history. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) throws ResourceNotFoundException {
        memberService.deleteById(id);
    }

    @GetMapping("/{id}/history")
    public List<History> history(@PathVariable long id) throws ResourceNotFoundException {
        memberService.findById(id);
        return historyService.findByMember(id);
    }

    /**
     * Renews a member's subscription: records a history entry and makes it the member's
     * current subscription (idSubscription, dateStart, dateEnd), in one transaction.
     */
    @PostMapping("/{id}/renew")
    @ResponseStatus(HttpStatus.CREATED)
    public History renew(@PathVariable long id, @RequestBody History history)
            throws ResourceNotFoundException, BadResourceException {
        return memberService.renew(id, history);
    }
}
