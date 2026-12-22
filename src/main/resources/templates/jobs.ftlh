<#import "layout.ftlh" as layout>
<@layout.page pageTitle="Задачи">
<section class="card">
    <div class="section-heading">
        <h1>Задачи</h1>
        <a class="button" href="/">Новый конспект</a>
    </div>
    <p class="intro">Новые задачи сверху. Обновите страницу, чтобы увидеть актуальные статусы.</p>
    <#if jobs?has_content>
        <div class="table-scroll">
            <table>
                <caption class="sr-only">Все задачи на создание конспектов</caption>
                <thead>
                <tr>
                    <th scope="col">Создана</th>
                    <th scope="col">Лекция и ID</th>
                    <th scope="col">Ссылка на видео</th>
                    <th scope="col">Статус</th>
                </tr>
                </thead>
                <tbody>
                <#list jobs as job>
                    <tr>
                        <td><time datetime="${job.createdAt}">${job.createdAtLabel}</time></td>
                        <td>
                            <strong>${job.title}</strong>
                            <small class="job-id">${job.id}</small>
                        </td>
                        <td class="video-url">${job.videoUrl}</td>
                        <td>
                            <span class="status">${job.status}</span>
                            <#if job.error?has_content>
                                <p>${job.error}</p>
                            <#elseif job.pdfReady>
                                <p><a class="button" href="/jobs/${job.id}/pdf">Скачать PDF</a></p>
                            <#elseif job.processing>
                                <p>${job.phase}</p>
                            </#if>
                        </td>
                    </tr>
                </#list>
                </tbody>
            </table>
        </div>
    <#else>
        <p class="empty">Задач пока нет. Создайте первый конспект.</p>
    </#if>
</section>
</@layout.page>
