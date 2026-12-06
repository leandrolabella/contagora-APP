import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Em desenvolvimento o Vite (porta 5174) repassa /api para o Spring Boot do Parte Certa (porta 8081).
// Para o navegador tudo é a mesma origem, então o cookie de sessão e o CSRF funcionam igual à produção.
// Portas próprias para não colidir com outros projetos rodando na mesma máquina.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5174,
    strictPort: true,
    proxy: {
      '/api': 'http://localhost:8081',
    },
  },
});
