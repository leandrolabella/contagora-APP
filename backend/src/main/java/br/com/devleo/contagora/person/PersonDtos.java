package br.com.devleo.contagora.person;

import br.com.devleo.contagora.common.text.PersonName;

public final class PersonDtos {

    private PersonDtos() {}

    public record PersonRequest(@PersonName String name) {}

    public record PersonResponse(Long id, String name, boolean owner) {

        public static PersonResponse from(Person person) {
            return new PersonResponse(person.getId(), person.getName(), person.isOwner());
        }
    }
}
