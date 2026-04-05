#pragma once

#include <vulkan/vulkan.h>
#include <android/native_window.h>
#include <android/log.h>
#include <vector>
#include <array>
#include <cmath>
#include <chrono>

#define LOG_TAG "ZenFlow"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace zenflow {

// Push constants for the fractal compute/fragment shader
struct FractalParams {
    float time;
    float scale;
    float velocityX;
    float velocityY;
    float fractalPower;       // Mandelbulb power (typically 8.0)
    int   maxIterations;      // Dynamic iteration cap
    float luminancePulse;     // 0.15 Hz breathing oscillation
    float vignetteStrength;
    float resolution[2];
    float colorPhase;         // Depth-driven palette phase
    float thermalThrottle;    // 1.0 = normal, >1.0 = increased step size
};

class VulkanEngine {
public:
    VulkanEngine();
    ~VulkanEngine();

    bool initialize(ANativeWindow* window);
    void shutdown();
    void drawFrame(float deltaTime, float touchVelX, float touchVelY);
    void onSurfaceChanged(ANativeWindow* window);
    void setThermalThrottle(float factor);

    bool isInitialized() const { return initialized_; }

private:
    bool createInstance();
    bool createSurface(ANativeWindow* window);
    bool pickPhysicalDevice();
    bool createLogicalDevice();
    bool createSwapchain();
    bool createRenderPass();
    bool createDescriptorSetLayout();
    bool createGraphicsPipeline();
    bool createFramebuffers();
    bool createCommandPool();
    bool createCommandBuffers();
    bool createSyncObjects();
    bool createVertexBuffer();

    VkShaderModule createShaderModule(const std::vector<uint32_t>& code);
    std::vector<uint32_t> getVertexShaderSPIRV();
    std::vector<uint32_t> getFragmentShaderSPIRV();

    void cleanupSwapchain();
    void recreateSwapchain();

    // Vulkan handles
    VkInstance instance_ = VK_NULL_HANDLE;
    VkPhysicalDevice physicalDevice_ = VK_NULL_HANDLE;
    VkDevice device_ = VK_NULL_HANDLE;
    VkQueue graphicsQueue_ = VK_NULL_HANDLE;
    VkSurfaceKHR surface_ = VK_NULL_HANDLE;
    VkSwapchainKHR swapchain_ = VK_NULL_HANDLE;
    VkRenderPass renderPass_ = VK_NULL_HANDLE;
    VkPipelineLayout pipelineLayout_ = VK_NULL_HANDLE;
    VkPipeline graphicsPipeline_ = VK_NULL_HANDLE;
    VkCommandPool commandPool_ = VK_NULL_HANDLE;
    VkDescriptorSetLayout descriptorSetLayout_ = VK_NULL_HANDLE;
    VkBuffer vertexBuffer_ = VK_NULL_HANDLE;
    VkDeviceMemory vertexBufferMemory_ = VK_NULL_HANDLE;

    std::vector<VkImage> swapchainImages_;
    std::vector<VkImageView> swapchainImageViews_;
    std::vector<VkFramebuffer> swapchainFramebuffers_;
    std::vector<VkCommandBuffer> commandBuffers_;

    VkSemaphore imageAvailableSemaphore_ = VK_NULL_HANDLE;
    VkSemaphore renderFinishedSemaphore_ = VK_NULL_HANDLE;
    VkFence inFlightFence_ = VK_NULL_HANDLE;

    VkFormat swapchainImageFormat_ = VK_FORMAT_R8G8B8A8_SRGB;
    VkExtent2D swapchainExtent_ = {0, 0};

    uint32_t graphicsQueueFamily_ = 0;

    // State
    ANativeWindow* window_ = nullptr;
    bool initialized_ = false;
    float totalTime_ = 0.0f;
    float currentScale_ = 1.0f;
    float thermalThrottle_ = 1.0f;

    // Droste effect constants
    static constexpr float SCALE_WRAP_THRESHOLD = 100.0f;
    static constexpr float VELOCITY_CONSTANT = 0.3f;
};

} // namespace zenflow
