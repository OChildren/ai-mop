package com.aimop.service;

import com.aimop.entity.Activity;

/**
 * 活动缓存信息
 */
public interface ActivityCacheService {

    /**
     * 通过 id 获取活动信息
     *
     * @param id
     * @return 返回活动信息
     */
    Activity get(Long id);

    /**
     * 写活动到缓存中
     *
     * @param activity
     * @return 返回活动编码
     */
    void set(Activity activity, Long id);

    /**
     * 删除在缓存中的活动
     *
     * @param id
     */
    void delete(Long id);
}
