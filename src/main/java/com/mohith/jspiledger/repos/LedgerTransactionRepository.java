package com.mohith.jspiledger.repos;

import com.mohith.jspiledger.model.LedgerTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LedgerTransactionRepository extends JpaRepository<LedgerTransaction, Long> {

    List<LedgerTransaction> findBytid(long tid);

    List<LedgerTransaction> findBytidIn(Iterable<Long> tids);

    @Query("SELECT L FROM LedgerTransaction L WHERE parentTID = :tid")
    List<LedgerTransaction> findByParentId(@Param("tid") long tid);

    @Modifying
    @Query(value = "UPDATE LedgerTransaction SET parentTID = :pi WHERE tid = :ci")
    void updateReveredSuccessId(@Param("ci") long currentID, @Param("pi") long parentId);

    @Query("SELECT L from LedgerTransaction L WHERE time BETWEEN :startTime AND :endTime ORDER BY time, tid")
    List<LedgerTransaction> findByTimeRange(Long startTime, Long endTime);


    @Query("SELECT L from LedgerTransaction L WHERE user.uid = :uid ORDER BY time desc LIMIT :size OFFSET :offset")
    List<LedgerTransaction> findByUserId(@Param("uid") long userId, @Param("size") int pageSize, @Param("offset") int pageNum);
}
