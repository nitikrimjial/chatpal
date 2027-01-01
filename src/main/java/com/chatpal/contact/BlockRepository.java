package com.chatpal.contact;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BlockRepository extends JpaRepository<Block, BlockId> {

    @Query("select b from Block b join fetch b.blocked p where b.id.blockerId = :blockerId order by p.username")
    List<Block> findAllOf(long blockerId);

    /** Blocks by this person and blocks of this person. */
    @Query("select b.id from Block b where b.id.blockerId = :userId or b.id.blockedId = :userId")
    List<BlockId> findInvolving(long userId);

    @Query("select b.id from Block b where b.id.blockerId in :userIds and b.id.blockedId in :userIds")
    List<BlockId> findAmong(Collection<Long> userIds);

    @Query("select count(b) from Block b where b.id.blockerId = :blockerId")
    long countOf(long blockerId);
}
