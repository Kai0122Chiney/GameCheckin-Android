package com.local.gamecheckin;
final class OverlayText {
    static String name(String game){return game.equals(Store.ZZ)?"绝区零":game.equals(Store.GS)?"原神":game.equals(Store.WW)?"鸣潮":game.equals(Store.PGR)?"战双":game.equals(Store.AK)?"明日方舟":"终末地";}
    static String title(String game,boolean verify,boolean roles){return roles?"读取"+name(game)+"角色":(verify?"核验":"执行")+name(game)+"签到";}
    static String stage(String s){
        if(s.contains("等待你关闭补签窗口"))return "已暂停 · 请关闭补签窗口";
        if(s.contains("截图文字定位")||s.contains("网页控件暂不可读"))return "识别当前页面";
        if(s.contains("网页控件已恢复"))return "继续核验记录";
        if(s.contains("等待网页控件"))return "等待网页控件就绪";
        if(s.contains("关闭社区积分"))return "关闭社区提示";
        if(s.contains("暂不更新库街区"))return "跳过社区更新";
        if(s.contains("等待游戏频道位置稳定"))return "等待频道稳定";
        if(s.contains("签到网页网络连接异常"))return "网络异常 · 等待重试";
        if(s.contains("系统窗口暂时遮挡"))return "已暂停 · 等待处理完成";
        if(s.contains("返回社区顶部"))return "恢复签到入口";
        if(s.contains("本地文字识别"))return s.contains("领取记录")?"识别领取记录":"识别签到入口";
        if(s.contains("定位领取记录")||s.contains("等待领取记录文字"))return "识别领取记录";
        if(s.startsWith("等待系统面板收起，可"))return "已暂停 · 等待收起面板";
        if(s.contains("系统面板已收起"))return "面板已收起，继续核验";
        if(s.contains("关闭青少年模式提示"))return "关闭模式提示";
        if(s.contains("界面被打断"))return "任务暂停，正在恢复";
        if(s.contains("界面已恢复"))return "已恢复，重新核验记录";
        if(s.contains("等待系统面板"))return "任务停止，等待面板收起";
        if(s.contains("签到页仍在加载"))return "等待页面加载";
        if(s.contains("正在停止"))return "正在停止";
        if(s.contains("本次检查结束"))return "任务结束";
        if(s.contains("等待系统启动授权"))return "等待启动授权";
        if(s.contains("已确认今天")||s.contains("已确认今日"))return "今日签到已确认";
        if(s.contains("已读取角色"))return "角色已读取";
        if(s.contains("暂不开启官方签到提醒"))return "关闭签到提醒";
        if(s.contains("读取官方角色"))return "读取角色列表";
        if(s.contains("已匹配绑定角色"))return "角色已确认";
        if(s.contains("暂无领取记录"))return "今日尚未签到";
        if(s.contains("正在发放")||s.contains("记录待更新"))return "奖励发放中";
        if(s.contains("领取操作已提交")||s.contains("领取操作已开始"))return "核验领取结果";
        if(s.contains("领取今日"))return "领取今日奖励";
        if(s.contains("关闭记录后领取"))return "准备领取今日奖励";
        if(s.contains("核对当前角色")||s.contains("核对游戏角色"))return "核对当前角色";
        if(s.contains("关闭成功提示")||s.contains("关闭领取记录"))return "返回签到页面";
        if(s.contains("关闭残留")||s.contains("成功页"))return "返回签到页面";
        if(s.contains("重新打开")||s.contains("重新加载")||s.contains("返回后重开"))return "重新加载页面";
        if(s.contains("网络")||s.contains("空白")||s.contains("等待")||s.contains("加载"))return "等待页面加载";
        if(s.contains("角色标签")||s.contains("绑定角色")||s.contains("区服"))return "核对当前角色";
        if(s.contains("领取记录")||s.contains("重新核验")||s.contains("查询今日记录"))return "查询领取记录";
        if(s.contains("开屏")||s.contains("广告"))return "处理开屏广告";
        if(s.contains("切换")&&(s.contains("游戏")||s.contains("版区")))return "切换游戏版区";
        if(s.contains("进入森空岛版区"))return "进入游戏版区";
        if(s.contains("签到福利")||s.contains("每日签到入口")||s.contains("进入游戏签到")||s.contains("复用当前"))return "进入签到页面";
        if(s.contains("当前为其他页面")||s.contains("返回上一层"))return "定位签到入口";
        if(s.contains("正在打开")||s.contains("系统启动"))return "打开官方社区";
        if(s.contains("退出当前社区"))return "完成本项检查";
        return null;
    }
}
