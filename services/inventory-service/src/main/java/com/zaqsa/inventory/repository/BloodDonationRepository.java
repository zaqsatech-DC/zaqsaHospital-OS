package com.zaqsa.inventory.repository;

import com.zaqsa.inventory.entity.BloodDonation;
import com.zaqsa.inventory.entity.BloodGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BloodDonationRepository extends JpaRepository<BloodDonation, Long> {

    List<BloodDonation> findByBranchIdOrderByDonationDateDesc(Long branchId);

    List<BloodDonation> findByBranchIdAndBloodGroup(Long branchId, BloodGroup bloodGroup);
}
