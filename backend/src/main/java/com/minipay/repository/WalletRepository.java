package com.minipay.repository;

import com.minipay.model.Wallet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    @Query("select w from Wallet w where w.user.email = :email")
    Optional<Wallet> findByUserEmail(@Param("email") String email);

    /** Only the id: we must not load the wallet row before locking it, or we could work with an old balance. */
    @Query("select w.id from Wallet w where w.user.email = :email")
    Optional<Long> findIdByUserEmail(@Param("email") String email);

    /** "SELECT ... FOR UPDATE": other transactions wait here until this one commits or rolls back. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.id = :id")
    Optional<Wallet> findByIdForUpdate(@Param("id") Long id);
}
