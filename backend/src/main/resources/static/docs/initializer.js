window.addEventListener('DOMContentLoaded', () => {
  SwaggerUIBundle({
    url: '/docs/openapi.yaml',
    dom_id: '#swagger-ui',
    deepLinking: true,
    persistAuthorization: false,
    queryConfigEnabled: false,
    validatorUrl: null,
    supportedSubmitMethods: ['get', 'post', 'patch'],
    presets: [SwaggerUIBundle.presets.apis],
  });
});
