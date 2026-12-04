package com.aireview.mapper;

import com.aireview.entity.Note;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface NoteMapper extends BaseMapper<Note> {

    /** 删除事务内锁定本人笔记行并读取权威版本。 */
    @Select("SELECT * FROM note WHERE id = #{id} AND user_id = #{userId} FOR UPDATE")
    Note selectByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    /** 管理员跨用户删除时锁定任意笔记行。 */
    @Select("SELECT * FROM note WHERE id = #{id} FOR UPDATE")
    Note selectByIdForUpdate(@Param("id") Long id);
}
