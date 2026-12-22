<#import "layout.ftlh" as layout>
<@layout.page pageTitle="Новый конспект">
<section class="card form-card">
    <h1>Создать конспект</h1>
    <p class="intro">Укажите название лекции и публичную ссылку на MP4 на Яндекс Диске.</p>
    <#if error?has_content>
        <p class="alert" role="alert">${error}</p>
    </#if>
    <form method="post" action="/jobs" accept-charset="UTF-8">
        <label for="title">Название лекции</label>
        <input id="title" name="title" type="text" value="${lectureTitle}" required>
        <label for="videoUrl">Ссылка на видео</label>
        <input id="videoUrl" name="videoUrl" type="text" value="${videoUrl}" required
               aria-describedby="video-hint">
        <p id="video-hint" class="hint">Откройте доступ к видео по ссылке в Яндекс Диске.</p>
        <button type="submit">Создать конспект</button>
    </form>
</section>
</@layout.page>
