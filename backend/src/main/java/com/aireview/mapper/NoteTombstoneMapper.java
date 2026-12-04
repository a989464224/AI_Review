package com.aireview.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface NoteTombstoneMapper {
    @Insert("INSERT INTO note_tombstone(note_id, search_version) VALUES(#{id}, #{version}) " +
        "ON DUPLICATE KEY UPDATE search_version = GREATEST(search_version, VALUES(search_version)), deleted_at=CURRENT_TIMESTAMP")
    int upsert(@Param("id") long id, @Param("version") long version);

    @Select("SELECT search_version FROM note_tombstone WHERE note_id=#{id}")
    Long findVersion(@Param("id") long id);
}
