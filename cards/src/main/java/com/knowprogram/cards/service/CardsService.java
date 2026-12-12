package com.knowprogram.cards.service;

import com.knowprogram.cards.dto.CardsDto;
import com.knowprogram.cards.entity.Cards;
import com.knowprogram.cards.exception.CardAlreadyExistsException;
import com.knowprogram.cards.exception.ResourceNotFoundException;
import com.knowprogram.cards.mapper.CardsMapper;
import com.knowprogram.cards.repository.CardsRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.knowprogram.cards.constants.CardsConstants;

import java.util.Optional;
import java.util.Random;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CardsService {

    private static final Logger logger = LoggerFactory.getLogger(CardsService.class);

    private final CardsRepository cardsRepository;

    // Business metric: counter "cards.operations" with tag operation=created/updated/deleted.
    private final MeterRegistry meterRegistry;

    /**
     * @param mobileNumber - Mobile Number of the Customer
     */
    public void createCard(String mobileNumber) {
        Optional<Cards> optionalCards = cardsRepository.findByMobileNumber(mobileNumber);
        if (optionalCards.isPresent()) {
            logger.warn("Card already registered with mobileNumber: {}", mobileNumber);
            throw new CardAlreadyExistsException("Card already registered with given mobileNumber " + mobileNumber);
        }
        Cards newCard = cardsRepository.save(createNewCard(mobileNumber));
        logger.debug("Created new card with cardNumber: {} for mobileNumber: {}",
            newCard.getCardNumber(), mobileNumber);
        meterRegistry.counter("cards.operations", "operation", "created").increment();
    }

    /**
     * @param mobileNumber - Mobile Number of the Customer
     * @return the new card details
     */
    private Cards createNewCard(String mobileNumber) {
        Cards newCard = new Cards();
        long randomCardNumber = 100000000000L + new Random().nextInt(900000000);
        newCard.setCardNumber(Long.toString(randomCardNumber));
        newCard.setMobileNumber(mobileNumber);
        newCard.setCardType(CardsConstants.CREDIT_CARD);
        newCard.setTotalLimit(CardsConstants.NEW_CARD_LIMIT);
        newCard.setAmountUsed(0);
        newCard.setAvailableAmount(CardsConstants.NEW_CARD_LIMIT);
        return newCard;
    }

    /**
     *
     * @param mobileNumber - Input mobile Number
     * @return Card Details based on a given mobileNumber
     */
    public CardsDto fetchCard(String mobileNumber) {
        Cards cards = cardsRepository.findByMobileNumber(mobileNumber).orElseThrow(
            () -> new ResourceNotFoundException("Card", "mobileNumber", mobileNumber)
        );
        return CardsMapper.mapToCardsDto(cards, new CardsDto());
    }

    /**
     *
     * @param cardsDto - CardsDto Object
     * @return boolean indicating if the update of card details is successful or not
     */
    public boolean updateCard(CardsDto cardsDto) {
        Cards cards = cardsRepository.findByCardNumber(cardsDto.getCardNumber()).orElseThrow(
            () -> new ResourceNotFoundException("Card", "CardNumber", cardsDto.getCardNumber()));
        CardsMapper.mapToCards(cardsDto, cards);
        cardsRepository.save(cards);
        logger.debug("Updated card with cardNumber: {}", cardsDto.getCardNumber());
        meterRegistry.counter("cards.operations", "operation", "updated").increment();
        return true;
    }

    /**
     * @param mobileNumber - Input MobileNumber
     * @return boolean indicating if the delete of card details is successful or not
     */
    public boolean deleteCard(String mobileNumber) {
        Cards cards = cardsRepository.findByMobileNumber(mobileNumber).orElseThrow(
            () -> new ResourceNotFoundException("Card", "mobileNumber", mobileNumber)
        );
        cardsRepository.deleteById(cards.getCardId());
        logger.debug("Deleted card with cardNumber: {}", cards.getCardNumber());
        meterRegistry.counter("cards.operations", "operation", "deleted").increment();
        return true;
    }

}
