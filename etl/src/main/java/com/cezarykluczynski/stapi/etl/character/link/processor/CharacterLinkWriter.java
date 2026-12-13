package com.cezarykluczynski.stapi.etl.character.link.processor;

import com.cezarykluczynski.stapi.model.character.entity.Character;
import com.cezarykluczynski.stapi.model.character.repository.CharacterRepository;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.stereotype.Service;

@Service
public class CharacterLinkWriter implements ItemWriter<Character> {

	private final CharacterRepository characterRepository;

	public CharacterLinkWriter(CharacterRepository characterRepository) {
		this.characterRepository = characterRepository;
	}

	@Override
	public void write(Chunk<? extends Character> items) throws Exception {
		characterRepository.saveAll(items.getItems());
	}

}
