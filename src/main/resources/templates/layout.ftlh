<#macro page pageTitle>
<!doctype html>
<html lang="ru">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${pageTitle} — Конспекты лекций</title>
    <link rel="stylesheet" href="/styles.css">
</head>
<body>
<header>
    <nav aria-label="Главная навигация">
        <a class="brand" href="/">Конспекты лекций</a>
        <a href="/jobs">Все задачи</a>
    </nav>
</header>
<main><#nested></main>
</body>
</html>
</#macro>
