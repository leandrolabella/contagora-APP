package br.com.devleo.partecerta.person;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.devleo.partecerta.person.PersonDtos.PersonRequest;
import br.com.devleo.partecerta.person.PersonDtos.PersonResponse;
import br.com.devleo.partecerta.security.AuthenticatedUser;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/people")
public class PersonController {

    private final PersonService personService;

    public PersonController(PersonService personService) {
        this.personService = personService;
    }

    @GetMapping
    public List<PersonResponse> list(@AuthenticationPrincipal AuthenticatedUser me) {
        return personService.list(me.id()).stream().map(PersonResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PersonResponse create(@AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody PersonRequest request) {
        return PersonResponse.from(personService.create(me.id(), request.name()));
    }

    @PutMapping("/{personId}")
    public PersonResponse rename(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long personId,
            @Valid @RequestBody PersonRequest request) {
        return PersonResponse.from(personService.rename(me.id(), personId, request.name()));
    }

    @DeleteMapping("/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable Long personId) {
        personService.delete(me.id(), personId);
    }
}
