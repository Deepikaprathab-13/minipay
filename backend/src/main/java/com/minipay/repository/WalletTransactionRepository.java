package com.minipay.repository;

import com.minipay.model.TransactionType;
import com.minipay.model.Wallet;
import com.minipay.model.WalletTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    /** Everything that came into or went out of this wallet, newest first. */
    @Query(value = "select t from WalletTransaction t "
            + "where t.fromWallet = :wallet or t.toWallet = :wallet "
            + "order by t.createdAt desc, t.id desc",
            countQuery = "select count(t) from WalletTransaction t "
                    + "where t.fromWallet = :wallet or t.toWallet = :wallet")
    Page<WalletTransaction> findForWallet(@Param("wallet") Wallet wallet, Pageable pageable);

    @Query(value = "select t from WalletTransaction t "
            + "where (t.fromWallet = :wallet or t.toWallet = :wallet) and t.type = :type "
            + "order by t.createdAt desc, t.id desc",
            countQuery = "select count(t) from WalletTransaction t "
                    + "where (t.fromWallet = :wallet or t.toWallet = :wallet) and t.type = :type")
    Page<WalletTransaction> findForWalletAndType(@Param("wallet") Wallet wallet,
                                                 @Param("type") TransactionType type,
                                                 Pageable pageable);

    Optional<WalletTransaction> findByFromWalletIdAndIdempotencyKey(Long fromWalletId, String idempotencyKey);

    long countByFromWallet(Wallet fromWallet);
}
