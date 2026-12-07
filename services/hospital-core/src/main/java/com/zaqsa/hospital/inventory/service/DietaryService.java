package com.zaqsa.hospital.inventory.service;

import com.zaqsa.hospital.inventory.dto.DietOrderCreateDto;
import com.zaqsa.hospital.inventory.dto.DietOrderDto;
import com.zaqsa.hospital.inventory.dto.MealDeliveryCreateDto;
import com.zaqsa.hospital.inventory.dto.MealDeliveryDto;
import com.zaqsa.hospital.inventory.entity.DietOrder;
import com.zaqsa.hospital.inventory.entity.MealDelivery;
import com.zaqsa.hospital.inventory.exception.BusinessRuleViolationException;
import com.zaqsa.hospital.inventory.exception.ResourceNotFoundException;
import com.zaqsa.hospital.inventory.repository.DietOrderRepository;
import com.zaqsa.hospital.inventory.repository.MealDeliveryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DietaryService {

    private final DietOrderRepository dietOrderRepository;
    private final MealDeliveryRepository mealDeliveryRepository;

    public DietOrderDto createDietOrder(DietOrderCreateDto dto) {
        List<DietOrder> activeOrders = dietOrderRepository.findByPatientIdAndStatus(dto.getPatientId(), DietOrder.Status.ACTIVE);
        for (DietOrder existing : activeOrders) {
            existing.setStatus(DietOrder.Status.MODIFIED);
            dietOrderRepository.save(existing);
        }

        DietOrder order = DietOrder.builder()
                .patientId(dto.getPatientId())
                .encounterId(dto.getEncounterId())
                .admissionId(dto.getAdmissionId())
                .dietType(dto.getDietType())
                .restrictions(dto.getRestrictions())
                .allergies(dto.getAllergies())
                .orderedBy(dto.getOrderedBy())
                .effectiveFrom(dto.getEffectiveFrom() != null ? dto.getEffectiveFrom() : LocalDate.now())
                .effectiveTo(dto.getEffectiveTo())
                .status(DietOrder.Status.ACTIVE)
                .build();

        DietOrder saved = dietOrderRepository.save(order);
        log.info("Created diet order id={} for patient={} dietType={}", saved.getId(), saved.getPatientId(), saved.getDietType());
        return toDietOrderDto(saved);
    }

    public MealDeliveryDto scheduleMealDelivery(MealDeliveryCreateDto dto) {
        DietOrder order = dietOrderRepository.findById(dto.getDietOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("DietOrder", dto.getDietOrderId()));

        if (order.getStatus() != DietOrder.Status.ACTIVE) {
            throw new BusinessRuleViolationException("Cannot schedule meal for non-ACTIVE diet order. Status: " + order.getStatus());
        }

        checkAllergies(order.getAllergies(), dto.getMealIngredients());

        MealDelivery delivery = MealDelivery.builder()
                .dietOrderId(order.getId())
                .patientId(order.getPatientId())
                .mealType(dto.getMealType())
                .deliveryDate(dto.getDeliveryDate())
                .status(dto.getPreparedBy() != null ? MealDelivery.Status.PREPARED : MealDelivery.Status.PLANNED)
                .preparedBy(dto.getPreparedBy())
                .build();

        MealDelivery saved = mealDeliveryRepository.save(delivery);
        log.info("Scheduled meal delivery id={} patient={} mealType={}", saved.getId(), saved.getPatientId(), saved.getMealType());
        return toMealDeliveryDto(saved);
    }

    public MealDeliveryDto markMealDelivered(Long deliveryId, Long deliveredBy) {
        MealDelivery delivery = mealDeliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("MealDelivery", deliveryId));
        if (delivery.getStatus() == MealDelivery.Status.DELIVERED || delivery.getStatus() == MealDelivery.Status.MISSED) {
            throw new BusinessRuleViolationException("Meal delivery already finalized with status: " + delivery.getStatus());
        }
        delivery.setStatus(MealDelivery.Status.DELIVERED);
        delivery.setDeliveredBy(deliveredBy);
        delivery.setDeliveredAt(LocalDateTime.now());
        return toMealDeliveryDto(mealDeliveryRepository.save(delivery));
    }

    @Transactional(readOnly = true)
    public List<DietOrderDto> getPatientDietOrders(Long patientId) {
        return dietOrderRepository.findByPatientIdOrderByEffectiveFromDesc(patientId).stream()
                .map(this::toDietOrderDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MealDeliveryDto> getPatientMealDeliveries(Long patientId, LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return mealDeliveryRepository.findByPatientIdAndDeliveryDate(patientId, targetDate).stream()
                .map(this::toMealDeliveryDto)
                .toList();
    }

    private void checkAllergies(String patientAllergies, String mealIngredients) {
        if (patientAllergies == null || patientAllergies.isBlank() || mealIngredients == null || mealIngredients.isBlank()) {
            return;
        }
        String ingredientsLower = mealIngredients.toLowerCase();
        List<String> allergens = Arrays.stream(patientAllergies.split("[,;]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        for (String allergen : allergens) {
            if (ingredientsLower.contains(allergen.toLowerCase())) {
                throw new BusinessRuleViolationException("Allergy check failed: meal contains restricted allergen '" + allergen + "'");
            }
        }
    }

    private DietOrderDto toDietOrderDto(DietOrder o) {
        return DietOrderDto.builder()
                .id(o.getId())
                .patientId(o.getPatientId())
                .encounterId(o.getEncounterId())
                .admissionId(o.getAdmissionId())
                .dietType(o.getDietType())
                .restrictions(o.getRestrictions())
                .allergies(o.getAllergies())
                .orderedBy(o.getOrderedBy())
                .effectiveFrom(o.getEffectiveFrom())
                .effectiveTo(o.getEffectiveTo())
                .status(o.getStatus())
                .build();
    }

    private MealDeliveryDto toMealDeliveryDto(MealDelivery m) {
        return MealDeliveryDto.builder()
                .id(m.getId())
                .dietOrderId(m.getDietOrderId())
                .patientId(m.getPatientId())
                .mealType(m.getMealType())
                .deliveryDate(m.getDeliveryDate())
                .status(m.getStatus())
                .preparedBy(m.getPreparedBy())
                .deliveredBy(m.getDeliveredBy())
                .deliveredAt(m.getDeliveredAt())
                .build();
    }
}
