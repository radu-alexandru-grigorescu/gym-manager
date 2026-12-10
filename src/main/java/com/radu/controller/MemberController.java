package com.radu.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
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

    @Autowired
    private MemberService memberService;

    @Autowired
    private HistoryService historyService;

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
    public Member create(@RequestBody Member member) throws BadResourceException, ResourceAlreadyExistsException {
        member.setId(null);
        return memberService.save(member);
    }

    @PutMapping("/{id}")
    public Member update(@PathVariable long id, @RequestBody Member member)
            throws BadResourceException, ResourceNotFoundException {
        member.setId(id);
        memberService.update(member);
        return member;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) throws ResourceNotFoundException {
        memberService.deleteById(id);
    }

    @GetMapping("/{id}/history")
    public List<History> history(@PathVariable long id) throws ResourceNotFoundException {
        return historyService.findByIdmember(id);
    }

    /**
     * Renews a member's subscription: records a history entry and makes it the member's
     * current subscription (idSubscription, dateStart, dateEnd), in one transaction.
     */
    @PostMapping("/{id}/renew")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(rollbackFor = Exception.class)
    public History renew(@PathVariable long id, @RequestBody History history)
            throws ResourceNotFoundException, BadResourceException, ResourceAlreadyExistsException {
        Member member = memberService.findById(id);
        history.setId(null);
        history.setIdMember(id);
        History saved = historyService.save(history);

        member.setIdSubscription(history.getIdPackage());
        member.setDateStart(history.getDateStart());
        member.setDateEnd(history.getDateEnd());
        memberService.update(member);
        return saved;
    }
}
