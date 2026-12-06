package br.com.devleo.contagora.person;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class PersonDtos {

    private PersonDtos() {}

    public record PersonRequest(@NotBlank @Size(max = 100) String name) {}

    public record PersonResponse(Long id, String name, boolean owner) {

        public static PersonResponse from(Person person) {
            return new PersonResponse(person.getId(), person.getName(), person.isOwner());
        }
    }
}
