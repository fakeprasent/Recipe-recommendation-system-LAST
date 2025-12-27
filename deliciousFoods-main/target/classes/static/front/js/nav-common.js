// 统一前台导航栏渲染
(function () {
    const navItems = [
        {key: 'index', text: '首页', href: 'index.html', icon: 'fa fa-home'},
        {key: 'advertiser', text: '系统公告', href: 'advertiserInfo.html', icon: 'fa fa-bullhorn'},
        {key: 'menu', text: '菜谱', href: 'foodsMenuInfo.html', icon: 'fa fa-cutlery'},
        {key: 'material', text: '食材', href: 'foodsMaterialInfo.html', icon: 'fa fa-leaf'},
        {key: 'collect', text: '收藏', href: 'collectInfo.html', icon: 'fa fa-star'},
        {key: 'notes', text: '笔记', href: 'notesInfo.html', icon: 'fa fa-book'},
        {key: 'news', text: '饮食资讯', href: 'newsInfo.html', icon: 'fa fa-newspaper-o'},
        {key: 'message', text: '趣味答题', href: 'messageInfo.html', icon: 'fa fa-question-circle'}
    ];

    const detailMap = {
        foodsMenuInfoDetail: 'menu',
        foodsMaterialInfoDetail: 'material',
        collectInfoDetail: 'collect',
        notesInfoDetail: 'notes',
        newsInfoDetail: 'news'
    };

    function detectCurrent() {
        const file = (location.pathname.split('/').pop() || '').replace('.html', '') || 'index';
        return detailMap[file] || file || 'index';
    }

    function renderNav(user) {
        const current = detectCurrent();
        document.querySelectorAll('.main-nav').forEach(nav => {
            // 清空并创建布局：左侧导航列表 + 右侧登录/注册/欢迎
            nav.innerHTML = '';
            nav.classList.add('nav-flex');

            const ul = document.createElement('ul');
            ul.classList.add('nav-list');
            nav.appendChild(ul);

            navItems.forEach(item => {
                const li = document.createElement('li');
                li.className = 'nav-item';
                const a = document.createElement('a');
                a.href = item.href;
                a.innerHTML = `<i class="${item.icon}"></i> ${item.text}`;
                if (item.key === current) {
                    a.classList.add('active');
                }
                li.appendChild(a);
                ul.appendChild(li);
            });

            if (user && user.level !== 3) {
                const li = document.createElement('li');
                li.className = 'nav-item';
                const a = document.createElement('a');
                a.href = '/end/page/foodsMenuInfo.html';
                a.target = '_blank';
                a.innerHTML = '<i class="fa fa-cog"></i> 后台系统';
                li.appendChild(a);
                ul.appendChild(li);
            }

            const authBox = document.createElement('div');
            authBox.className = 'nav-auth';
            if (user && user.name) {
                authBox.innerHTML = `
                    <span class="nav-user">欢迎，${user.name}</span>
                    <a href="javascript:void(0)" class="nav-link nav-logout">退出</a>
                `;
                authBox.querySelector('.nav-logout').addEventListener('click', () => {
                    fetch('/logout').then(() => {
                        location.href = '/front/index.html';
                    });
                });
            } else {
                authBox.innerHTML = `
                    <a href="/end/page/login.html" target="_blank" class="nav-link"><i class="fa fa-sign-in"></i> 登录</a>
                    <a href="/end/page/register.html" target="_blank" class="nav-link"><i class="fa fa-user-plus"></i> 注册</a>
                `;
            }
            nav.appendChild(authBox);
        });
    }

    function loadAuthAndRender() {
        fetch('/auth')
            .then(r => r.json())
            .then(res => {
                if (res && res.code === '0') {
                    renderNav(res.data || {});
                } else {
                    renderNav(null);
                }
            })
            .catch(() => renderNav(null));
    }

    // DOM ready 即可执行
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', loadAuthAndRender);
    } else {
        loadAuthAndRender();
    }
})();

