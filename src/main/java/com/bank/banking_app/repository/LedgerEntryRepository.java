package com.bank.banking_app.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bank.banking_app.entity.LedgerEntry;

@Repository
public interface LedgerEntryRepository
        extends JpaRepository<LedgerEntry, Long> {

}
